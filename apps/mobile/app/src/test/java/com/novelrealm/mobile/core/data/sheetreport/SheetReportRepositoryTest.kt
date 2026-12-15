package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.sheet.SourceSheet
import java.io.IOException
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.HttpException
import retrofit2.Response

private val READER = AccountKey("7")
private const val WORKER = "sheet-reports"
private const val HOST = "https://alpha.example.org"

/** A sheet of [count] chapters of the novel at [url], listed newest first as a source lists them. */
private fun sheetOf(count: Int, url: String = "/novels/a") = SourceSheet("alpha", "en", SNovel(url, "A"),
    (count downTo 1).map { SChapter("$HOST$url/$it", "Chapter $it", it.toFloat()) })

private fun httpError(code: Int) = HttpException(Response.error<Any>(code, "".toResponseBody()))

class SheetReportRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val api = FakeSheetApi()

    private fun TestScope.repository(): Pair<SheetReportRepository, PendingSheetStore> {
        val pending = PendingSheetStore(folder.root, backgroundScope, StandardTestDispatcher(testScheduler))

        pending.onSessionStarted(READER)

        return SheetReportRepository(api, pending, StandardTestDispatcher(testScheduler)) to pending
    }

    @Test
    fun aLongSheetGoesOldestFirstInSlicesAndGivesTheIdOfEachChapter() = runTest {
        val (reports, _) = repository()

        val reported = reports.report(sheetOf(2_500))

        assertEquals(listOf(2_000, 500), api.reports.map { it.chapters.size })
        assertEquals("$HOST/novels/a/1", api.reports.first().chapters.first().address)
        assertEquals(12L to 30L, reported?.novelId to reported?.editionId)
        assertEquals(100L, reported?.chapterIdOf("$HOST/novels/a/1"))
        assertEquals(2_599L, reported?.chapterIdOf("$HOST/novels/a/2500"))
    }

    @Test
    fun aSheetIsBuiltAndSentOnTheDispatcherOfTheReportsAndTellsTheNumbersAndWhetherItCreatedTheWork() = runTest {
        val threads = mutableListOf<String>()
        val pending = PendingSheetStore(folder.root, backgroundScope, StandardTestDispatcher(testScheduler))

        api.onReport = { request ->
            threads += Thread.currentThread().name
            api.answer(request)
        }

        val reported = Executors.newSingleThreadExecutor { Thread(it, WORKER) }.asCoroutineDispatcher().use {
            SheetReportRepository(api, pending, it).report(sheetOf(2))
        }

        assertEquals(listOf(WORKER), threads)
        assertEquals(2, reported?.numberOf("$HOST/novels/a/2"))
        assertTrue(reported?.created == true)
    }

    @Test
    fun aSheetTheServerCannotReachWaitsWithTheSlicesLeftAndGoesOnceItAnswers() = runTest {
        val (reports, pending) = repository()

        api.onReport = { request -> if (api.reports.size == 2) throw IOException("offline") else api.answer(request) }

        val report = reports.submit(sheetOf(2_500))

        assertTrue(report is SheetReport.Waiting)
        assertTrue(pending.waiting.value)
        assertEquals(listOf(500), pending.sheets(READER).single().map { it.chapters.size })

        api.onReport = { api.answer(it) }

        assertTrue(reports.sendPending())
        assertEquals(emptyList<PendingSheet>(), pending.sheets(READER))
        assertFalse(pending.waiting.value)
    }

    @Test
    fun aLimitOfTheHourWaitsWhileARefusalIsDroppedForGood() = runTest {
        val (reports, pending) = repository()

        api.onReport = { throw httpError(429) }

        val limited = reports.submit(sheetOf(3))

        api.onReport = { throw httpError(422) }

        val refused = reports.submit(sheetOf(3, "/novels/b"))

        assertEquals(429, (limited as SheetReport.Waiting).error.code)
        assertEquals(422, (refused as SheetReport.Refused).error.code)
        assertEquals(listOf("/novels/a"), pending.sheets(READER).map { it.first().address })
        assertNull(reports.report(sheetOf(1, "/novels/c")))
    }

    @Test
    fun aRefusalOfAPageDropsTheSheetOfThatPageThatWaited() = runTest {
        val (reports, pending) = repository()

        api.onReport = { throw IOException("offline") }
        reports.submit(sheetOf(2))
        api.onReport = { throw httpError(422) }

        assertTrue(reports.sendPending())
        assertTrue(pending.sheets(READER).isEmpty())
    }

    @Test
    fun signedOutTheSheetsWaitForTheirAccountAndNothingIsSent() = runTest {
        val (reports, pending) = repository()

        api.onReport = { throw IOException("offline") }
        reports.submit(sheetOf(2))
        pending.onSessionEnded()

        val sent = api.reports.size

        assertTrue(reports.sendPending())
        assertEquals(sent, api.reports.size)

        pending.onSessionStarted(READER)
        runCurrent()

        assertTrue(pending.waiting.value)
    }
}
