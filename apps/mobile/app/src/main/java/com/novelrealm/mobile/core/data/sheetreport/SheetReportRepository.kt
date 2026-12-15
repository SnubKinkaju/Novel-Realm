package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.client.api.SheetApi
import com.novelrealm.client.model.SheetReportResponse
import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SheetReporter
import com.novelrealm.mobile.core.data.source.sheet.SourceSheet
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.WriteFate
import com.novelrealm.mobile.core.network.safeApiCall
import com.novelrealm.mobile.core.network.writeFate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What became of the report of a sheet. */
sealed interface SheetReport {

    /** The server keeps the sheet: its work, its edition and the ids of its chapters. */
    data class Reported(val sheet: ReportedSheet) : SheetReport

    /**
     * The server was not reached, failed for now, or asks to wait, such as after too many reports within the hour: the
     * sheet waits on the device and goes once the server takes it.
     */
    data class Waiting(val error: ApiResult.Error) : SheetReport

    /** The server refuses the sheet for good, such as a source it does not know: it is not sent again. */
    data class Refused(val error: ApiResult.Error) : SheetReport
}

/** How the calls of one sheet went: all of them, or the first that did not, with those left to send. */
private sealed interface Delivery {
    data class Done(val answers: List<SheetReportResponse>) : Delivery

    data class Stopped(val error: ApiResult.Error, val left: PendingSheet) : Delivery
}

/**
 * Reports the sheets of the novels read on the sites, as `POST /api/sheets` takes them: in calls of at most 2,000
 * chapters, each of them idempotent and add-only on the server. A report the server does not take for now waits in
 * [pending], under the retry policy of every write the app must deliver ([writeFate]), and [sendPending] delivers it
 * later; one it refuses for good is dropped. A sheet of thousands of chapters takes a while to build and to encode,
 * which [dispatcher] does, away from the main thread a page reports from.
 */
class SheetReportRepository(
    private val api: SheetApi,
    private val pending: PendingSheetStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : SheetReporter {

    override suspend fun report(sheet: SourceSheet): ReportedSheet? = (submit(sheet) as? SheetReport.Reported)?.sheet

    /** Reports [sheet] now, and keeps what the server did not take for now. */
    suspend fun submit(sheet: SourceSheet): SheetReport = withContext(dispatcher) {
        val owner = pending.account
        val calls = sheet.requests()
        val delivery = deliver(calls)

        settle(delivery, calls, owner)
        delivery.asReport()
    }

    /**
     * Sends what waits for the account signed in, the oldest first: false when the server is still out of reach, the
     * session ended, or a sheet came meanwhile, to try later. Signed out, nothing is sent: the sheets wait for their
     * account.
     */
    suspend fun sendPending(): Boolean {
        val owner = pending.account ?: return true
        val stopped = pending.sheets(owner).any { sheet -> !send(sheet, owner) }

        return !stopped && pending.sheets(owner).isEmpty()
    }

    /** Sends [sheet] for [owner]: false when it must wait, or when the account changed meanwhile. */
    private suspend fun send(sheet: PendingSheet, owner: AccountKey): Boolean {
        if (pending.account != owner) return false

        val delivery = deliver(sheet)

        settle(delivery, sheet, owner)

        return delivery.asReport() !is SheetReport.Waiting
    }

    private suspend fun deliver(calls: PendingSheet): Delivery {
        val answers = mutableListOf<SheetReportResponse>()

        calls.forEachIndexed { index, call ->
            when (val answer = safeApiCall { api.report(call) }) {
                is ApiResult.Success -> answers += answer.data
                is ApiResult.Error -> return Delivery.Stopped(answer, calls.drop(index))
            }
        }

        return Delivery.Done(answers)
    }

    private suspend fun settle(delivery: Delivery, calls: PendingSheet, owner: AccountKey?) {
        val left = (delivery as? Delivery.Stopped)?.takeIf { it.error.writeFate == WriteFate.Later }?.left

        if (left != null) pending.keep(left, owner) else pending.forget(calls.page, owner)
    }
}

/**
 * A call that failed for now makes the sheet wait; any other failure refuses it, an answer that did not decode too: the
 * server took that call, but its ids are lost, and sending it again would only take another report of the hour.
 */
private fun Delivery.asReport(): SheetReport = when (this) {
    is Delivery.Done -> SheetReport.Reported(answers.reportedSheet())
    is Delivery.Stopped -> when (error.writeFate) {
        WriteFate.Later -> SheetReport.Waiting(error)
        WriteFate.Refused, WriteFate.Delivered -> SheetReport.Refused(error)
    }
}
