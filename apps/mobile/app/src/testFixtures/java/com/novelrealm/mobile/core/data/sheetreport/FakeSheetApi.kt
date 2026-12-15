package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.client.api.SheetApi
import com.novelrealm.client.model.ReportedChapterResponse
import com.novelrealm.client.model.SheetLookupRequest
import com.novelrealm.client.model.SheetLookupResponse
import com.novelrealm.client.model.SheetReportRequest
import com.novelrealm.client.model.SheetReportResponse
import com.novelrealm.mobile.core.data.source.sheet.addressOf

/**
 * A [SheetApi] that keeps every call and answers through [onReport] and [onLookup], which a test replaces: a report is
 * the work [novelId] and the edition [editionId], each chapter given an id from 100 in the order sent and its address
 * reduced to its path as the server keeps it; a lookup knows nothing.
 */
class FakeSheetApi(var novelId: Long = 12, var editionId: Long = 30) : SheetApi {

    val reports = mutableListOf<SheetReportRequest>()
    val lookups = mutableListOf<SheetLookupRequest>()

    var onReport: suspend (SheetReportRequest) -> SheetReportResponse = { request -> answer(request) }
    var onLookup: suspend (SheetLookupRequest) -> List<SheetLookupResponse> = { emptyList() }

    override suspend fun report(sheetReportRequest: SheetReportRequest): SheetReportResponse {
        reports += sheetReportRequest

        return onReport(sheetReportRequest)
    }

    override suspend fun lookup(sheetLookupRequest: SheetLookupRequest): List<SheetLookupResponse> {
        lookups += sheetLookupRequest

        return onLookup(sheetLookupRequest)
    }

    /** The answer of the server to [request], its chapters under the addresses sent. */
    fun answer(request: SheetReportRequest): SheetReportResponse {
        val first = reports.dropLast(1).sumOf { it.chapters.size }
        val chapters = request.chapters.mapIndexed { index, chapter ->
            val ordinal = first + index

            ReportedChapterResponse(addressOf(chapter.address), ordinal + 1, FIRST_CHAPTER_ID + ordinal, chapter.number)
        }

        return SheetReportResponse(chapters.size, chapters, created = first == 0, editionId, novelId)
    }

    /** What the lookup answers for the page [address] of the source [source], known as this work and edition. */
    fun known(source: String, address: String, readers: Long = 0, rating: Double = 0.0) =
        SheetLookupResponse(address, rating, editionId, novelId, if (rating > 0) 1 else 0, readers, source)

    private companion object {
        const val FIRST_CHAPTER_ID = 100L
    }
}
