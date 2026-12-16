package com.novelrealm.mobile.core.data.link

import androidx.work.ExistingWorkPolicy
import com.novelrealm.client.api.SheetApi
import com.novelrealm.client.model.ReportedChapterResponse
import com.novelrealm.client.model.SheetLookupRequest
import com.novelrealm.client.model.SheetLookupResponse
import com.novelrealm.client.model.SheetReportRequest
import com.novelrealm.client.model.SheetReportResponse
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chaptersync.ChapterSyncHarness
import com.novelrealm.mobile.core.data.chaptersync.FLOW_START
import com.novelrealm.mobile.core.data.linkreport.LaneSite
import com.novelrealm.mobile.core.data.linkreport.LinkLane
import com.novelrealm.mobile.core.data.linkreport.LinkLaneParts
import com.novelrealm.mobile.core.data.sheetreport.chaptersToReport
import com.novelrealm.mobile.core.data.source.PagedSource
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.core.database.novel
import com.novelrealm.mobile.core.database.write.NovelWriteLocks
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

private const val SERVER_NOVEL = 7L
private const val SERVER_EDITION = 70L
private const val SERVER_CHAPTER_BASE = 1_000L
private const val UNPROCESSABLE = 422
private const val TOO_MANY_REQUESTS = 429
private val JSON = "application/json".toMediaType()

/** The server's answers to the reports, each chapter's id derived from its address, or the [failure] it answers. */
private class FakeSheets(private val failure: Int? = null) : SheetApi {
    val reports = mutableListOf<SheetReportRequest>()

    override suspend fun report(sheetReportRequest: SheetReportRequest): SheetReportResponse {
        reports += sheetReportRequest
        failure?.let { throw HttpException(Response.error<Any>(it, "{}".toResponseBody(JSON))) }

        val chapters = sheetReportRequest.chapters.mapIndexed { index, chapter ->
            ReportedChapterResponse(chapter.address, index + 1, idOf(chapter.address), null)
        }

        return SheetReportResponse(chapters.size, chapters, reports.size == 1, SERVER_EDITION, SERVER_NOVEL)
    }

    override suspend fun lookup(sheetLookupRequest: SheetLookupRequest): List<SheetLookupResponse> =
        error("The lane never looks a novel up")

    companion object {
        fun idOf(address: String) = SERVER_CHAPTER_BASE + address.substringAfterLast('/').toLong()
    }
}

private class LaneFixture(val harness: ChapterSyncHarness, val api: FakeSheets, source: PagedSource) {
    val jobs = LinkJobRepository(harness.fixture.handler)
    val links = LinkRepository(harness.fixture.handler)
    val parts = LinkLaneParts(jobs, harness.novels, harness.chapters, links, { LaneSite("paged", "en", source) },
        harness.sync, LinkLookups(harness.fixture.handler)::getMovedFromWork)
    val lane = LinkLane(parts, api, NovelWriteLocks(), harness.clock)

    suspend fun report(novelId: Long) {
        jobs.enqueue(novelId, LinkReason.LIBRARY, FLOW_START)
        lane.drain { true }
    }

    suspend fun job(novelId: Long): LinkJob? =
        jobs.dueJobs(FLOW_START + 2.days, limit = 10).firstOrNull { it.novelId == novelId }
}

private class Lane(fixture: DatabaseFixture, signedIn: Boolean) {
    val signedIn = MutableStateFlow(signedIn)
    val runs = mutableListOf<Pair<String, Boolean>>()
    val requests = LinkRequests(LinkJobRepository(fixture.handler), LinkSession(fixture.handler, this.signedIn),
        { profile, expedited -> runs += profile to expedited })
    val profile = checkNotNull(fixture.profiles.session.value).key.name
}

private fun row(id: Long, order: Long, provisional: Boolean = false): Chapter =
    networkChapter(novelId = 1, index = id.toInt()).copy(id = id, sourceOrder = order, provisional = provisional)

private fun page(vararg numbers: Int) = numbers.map { SChapter("/chapter/$it", "Chapter $it", it.toFloat()) }

@OptIn(ExperimentalCoroutinesApi::class)
class LinkWorkerTest {

    @Test
    fun theIdsOfTheServerAreWrittenByTheAddressOfEachChapter() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.listedBefore(harness.fixture.novel())
        val chapters = harness.fixture.chapters(novel.id, 3)
        val lane = LaneFixture(harness, FakeSheets(), PagedSource(emptyList()))

        lane.report(novel.id)

        val linked = lane.links.getChapterLinks(novel.id).associate { it.chapterId to it.serverChapterId }

        assertEquals(chapters.associate { it.id to FakeSheets.idOf(it.url) }, linked)
        assertEquals(SERVER_EDITION, lane.links.getNovelLink(novel.id)?.serverEditionId)
        assertNull(lane.job(novel.id))
    }

    @Test
    fun aDeltaCarriesOnlyTheChaptersNewerThanTheLastLinkedOne() {
        val rows = listOf(row(4, 0), row(3, 1), row(2, 2), row(1, 3))

        assertEquals(listOf(4L), chaptersToReport(rows, linked = setOf(3, 2, 1)).map { it.id })
    }

    @Test
    fun aChapterInsertedMidListSendsTheCompleteListAgain() {
        val rows = listOf(row(3, 0), row(5, 1), row(2, 2), row(1, 3), row(9, 4, provisional = true))

        assertEquals(listOf(3L, 5L, 2L, 1L), chaptersToReport(rows, linked = setOf(3, 2, 1)).map { it.id })
    }

    @Test
    fun aRefusalWaitsADayAndAThrottleBacksOffAMinute() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val refused = harness.listedBefore(harness.fixture.novel("Refused"))
        val throttled = harness.listedBefore(harness.fixture.novel("Throttled"))

        harness.fixture.chapters(refused.id, 1)
        harness.fixture.chapters(throttled.id, 1)
        LaneFixture(harness, FakeSheets(UNPROCESSABLE), PagedSource(emptyList())).report(refused.id)

        val lane = LaneFixture(harness, FakeSheets(TOO_MANY_REQUESTS), PagedSource(emptyList()))

        lane.report(throttled.id)

        val refusal = checkNotNull(lane.job(refused.id))
        val throttle = checkNotNull(lane.job(throttled.id))

        assertEquals(FLOW_START + 1.days to FLOW_START, refusal.nextAt to refusal.refusedAt)
        assertEquals(FLOW_START + 1.minutes to null, throttle.nextAt to throttle.refusedAt)
        assertNull(lane.links.getNovelLink(throttled.id)?.serverEditionId)
    }

    @Test
    fun aFirstReportWaitsForTheWholePagedListOfTheSite() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.fixture.novel()
        val lane = LaneFixture(harness, FakeSheets(), PagedSource(listOf(page(6, 5), page(4, 3), page(2, 1))))

        lane.report(novel.id)

        val sent = lane.api.reports.single().chapters.map { it.address }

        assertEquals((1..6).map { "/chapter/$it" }, sent)
        assertNotNull(harness.novels.getNovelById(novel.id).chapterListCompleteAt)
    }

    @Test
    fun aSiteThatFailsMidListSendsNothingAndTriesAgainLater() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.fixture.novel()
        val source = PagedSource(listOf(page(4, 3), page(2, 1))).apply { failAt = 1 }
        val lane = LaneFixture(harness, FakeSheets(), source)

        lane.report(novel.id)

        assertEquals(0, lane.api.reports.size)
        assertEquals(FLOW_START + 1.minutes, lane.job(novel.id)?.nextAt)
    }

    @Test
    fun aReasonTheMemberWaitsOnWakesTheLaneExpeditedAndTheOthersDoNot() = runTest {
        val fixture = DatabaseFixture.open()
        val lane = Lane(fixture, signedIn = true)

        lane.requests.request(fixture.novel("Opened").id, LinkReason.COMMUNITY)
        lane.requests.request(fixture.novel("Kept").id, LinkReason.LIBRARY)

        assertEquals(listOf(lane.profile to true, lane.profile to false), lane.runs)
    }

    @Test
    fun aSignInWakesTheLaneForTheNovelsQueuedWhileSignedOut() = runTest {
        val fixture = DatabaseFixture.open()
        val lane = Lane(fixture, signedIn = false)

        lane.requests.request(fixture.novel().id, LinkReason.LIBRARY)
        lane.requests.followSignIn(backgroundScope)
        runCurrent()

        val asleep = lane.runs.toList()

        lane.signedIn.value = true
        runCurrent()

        assertEquals(emptyList<Pair<String, Boolean>>() to listOf(lane.profile to false), asleep to lane.runs)
    }

    @Test
    fun aSignInWithNoNovelWaitingLeavesTheLaneAsleep() = runTest {
        val fixture = DatabaseFixture.open()
        val lane = Lane(fixture, signedIn = false)

        lane.requests.followSignIn(backgroundScope)
        lane.signedIn.value = true
        runCurrent()

        assertEquals(emptyList<Pair<String, Boolean>>(), lane.runs)
    }

    @Test
    fun anExpeditedRunIsAskedAtOnceAndADelayedOneNever() {
        val now = LinkWorker.request(LaneRun("1", Duration.ZERO, ExistingWorkPolicy.KEEP, expedited = true))
        val later = LinkWorker.request(LaneRun("1", 1.minutes, ExistingWorkPolicy.REPLACE, expedited = true))
        val plain = LinkWorker.request(LaneRun("1", Duration.ZERO, ExistingWorkPolicy.KEEP))

        assertEquals(listOf(true, false, false), listOf(now, later, plain).map { it.workSpec.expedited })
    }
}
