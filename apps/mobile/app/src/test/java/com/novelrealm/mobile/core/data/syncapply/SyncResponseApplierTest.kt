package com.novelrealm.mobile.core.data.syncapply

import com.novelrealm.client.model.SyncChapterLink
import com.novelrealm.client.model.SyncChapterPull
import com.novelrealm.client.model.SyncNovelLink
import com.novelrealm.client.model.SyncNovelPull
import com.novelrealm.client.model.SyncResponse
import com.novelrealm.client.model.SyncSnapshot
import com.novelrealm.mobile.core.data.history.HistoryRepository
import com.novelrealm.mobile.core.data.history.HistoryUpdate
import com.novelrealm.mobile.core.data.link.LinkRepository
import com.novelrealm.mobile.core.data.syncbatch.BatchHeader
import com.novelrealm.mobile.core.data.syncbatch.SentRows
import com.novelrealm.mobile.core.data.syncbatch.SyncCollector
import com.novelrealm.mobile.core.data.novel.LibraryRepository
import com.novelrealm.mobile.core.data.syncrun.FakeSyncServer
import com.novelrealm.mobile.core.data.syncrun.SyncDevice
import com.novelrealm.mobile.core.database.write.NovelWriteLocks
import com.novelrealm.mobile.core.network.ApiResult
import java.util.UUID
import kotlin.time.Instant
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LIBRARY_QUERY = "FROM libraryView"
private const val COVER = "https://cdn.site.example/c.jpg"
private const val CHAPTERS = 1_200

/** The newest chapter of the server's list the phone holds, and a later chapter another device marked read. */
private const val LISTED = 100L
private const val MARKED = 110L

/**
 * A long pull applies in transactions of about [SYNC_CHUNK_ROWS] rows: a tap waits one of them at most, and the screens
 * observing the library run their query again at most once per transaction, never once per row.
 */
class SyncResponseApplierTest {

    @Test
    fun aLongPullAppliesInChunksAndTheLibraryRunsAgainOncePerChunk() = runTest {
        val server = FakeSyncServer()
        val phone = SyncDevice.open(server)
        val tablet = SyncDevice.open(server)

        phone.addNovel(chapters = CHAPTERS)
        phone.chapterRows().forEach { phone.markRead(it.id) }
        phone.sync()

        LibraryRepository(tablet.fixture.handler).getLibraryNovelAsFlow().launchIn(backgroundScope)
        runCurrent()

        val before = tablet.fixture.driver.queriesOf(LIBRARY_QUERY)

        tablet.sync()
        runCurrent()

        val requeries = tablet.fixture.driver.queriesOf(LIBRARY_QUERY) - before
        val chunks = (CHAPTERS + SYNC_CHUNK_ROWS - 1) / SYNC_CHUNK_ROWS

        assertTrue("$requeries re-queries for $chunks chunks", requeries in 2..chunks)
        assertEquals(CHAPTERS.toLong(), tablet.number("SELECT count(*) FROM chapter WHERE user_read = 1"))
    }

    @Test
    fun aPageIsCutIntoChunksOfAtMostFiveHundredRowsWithEachNovelsGroupsOnce() {
        val page = listOf(pulled("/long", CHAPTERS), pulled("/short", 10))
        val chunks = chunks(page)
        val slices = chunks.flatten()

        assertTrue(chunks.all { chunk -> chunk.sumOf { it.rows } <= SYNC_CHUNK_ROWS })
        assertEquals(CHAPTERS + 10, slices.sumOf { it.chapters.size })
        assertEquals(listOf("/long", "/short"), slices.filter { it.withGroups }.map { it.novel.url })
    }

    @Test
    fun aLaterSnapshotGivesItsCoverToARowTheSiteHasNotFilledAndNeverToAnInitializedOne() = runTest {
        val tablet = SyncDevice.open(FakeSyncServer())
        val applier = SyncResponseApplier(tablet.fixture.handler, NovelWriteLocks())

        applier.apply(page(pulled("/pulled", 0)), SentRows())
        tablet.addNovel("Held")
        tablet.execute("UPDATE novel SET state_initialized = 1, remote_cover = NULL WHERE remote_url = '/novel/held'")
        applier.apply(page(pulled("/pulled", 0, COVER), pulled("/novel/held", 0, COVER)), SentRows())

        assertEquals(COVER, tablet.text("SELECT remote_cover FROM novel WHERE remote_url = '/pulled'"))
        assertEquals(null, tablet.text("SELECT remote_cover FROM novel WHERE remote_url = '/novel/held'"))
    }

    @Test
    fun chaptersPulledInTwoPagesRankByTheirNumberTheNewestFirst() = runTest {
        val tablet = SyncDevice.open(FakeSyncServer())
        val applier = SyncResponseApplier(tablet.fixture.handler, NovelWriteLocks())

        applier.apply(page(pulled("/pulled", 15)), SentRows())
        applier.apply(page(pulled("/pulled", 18).let { it.copy(chapters = it.chapters.drop(15)) }), SentRows())

        val order = tablet.text("SELECT group_concat(remote_name, ',') FROM " +
            "(SELECT remote_name FROM chapter ORDER BY remote_order LIMIT 4)")

        assertEquals("Chapter 18,Chapter 17,Chapter 16,Chapter 15", order)
    }

    @Test
    fun anAnswerAppliedTwiceSubtractsTheReadingTimeSentOnce() = runTest {
        val server = FakeSyncServer()
        val device = SyncDevice.open(server)
        val chapter = device.addNovel("River", chapters = 1).let { device.chapterRows("River").single() }
        val history = HistoryRepository(device.fixture.handler)
        val applier = SyncResponseApplier(device.fixture.handler, NovelWriteLocks())

        history.upsertHistory(HistoryUpdate(chapter.id, Instant.fromEpochMilliseconds(1_000), 100))

        val batch = device.fixture.handler.await {
            SyncCollector().collect(this, BatchHeader(1, device.deviceId, null, null))
        }

        val answer = (server.send(batch.request) as ApiResult.Success).data

        history.upsertHistory(HistoryUpdate(chapter.id, Instant.fromEpochMilliseconds(2_000), 50))
        applier.apply(answer, batch.sent)
        applier.apply((server.send(batch.request) as ApiResult.Success).data, batch.sent)

        assertEquals(listOf(50L, 150L), listOf(
            device.number("SELECT read_duration_unsynced FROM history"),
            device.number("SELECT read_duration FROM history"),
        ))
    }

    @Test
    fun aPulledMarkLeavesTheNewestChapterOfTheServersListWhereTheListLeftIt() = runTest {
        val tablet = SyncDevice.open(FakeSyncServer())
        val applier = SyncResponseApplier(tablet.fixture.handler, NovelWriteLocks())
        val linked = pulled("/pulled", 0).copy(link = SyncNovelLink(editionId = 8, novelId = 7))

        applier.apply(page(linked), SentRows())

        val novelId = checkNotNull(tablet.number("SELECT id FROM novel WHERE remote_url = '/pulled'"))
        val marked = pulled("/pulled", MARKED.toInt()).chapters.last()
            .copy(link = SyncChapterLink(chapterId = MARKED, ordinal = MARKED.toInt()))

        LinkRepository(tablet.fixture.handler).advanceKnownChapter(novelId, LISTED)
        applier.apply(page(linked.copy(chapters = listOf(marked))), SentRows())

        assertEquals(listOf(MARKED, LISTED), listOf(
            tablet.number("SELECT server_chapter_id FROM chapter_link"),
            tablet.number("SELECT server_known_chapter_id FROM novel_link"),
        ))
    }

    private fun page(vararg novels: SyncNovelPull) = SyncResponse(
        appliedBatch = UUID.randomUUID(), categories = emptyList(), categoryMerges = emptyList(), clamped = emptyList(),
        cursor = "1", historyClears = emptyList(), merges = emptyList(), more = false, novels = novels.toList(),
        preferences = emptyList(), rejected = emptyList(), reset = false, serverTime = 0,
    )

    private fun pulled(url: String, chapters: Int, cover: String? = null) = SyncNovelPull(
        categories = emptyList(), chapterFlags = null,
        chapters = (1..chapters).map {
            SyncChapterPull(bookmark = null, durationTotal = 0, finished = null, history = null, link = null,
                name = "Chapter $it", number = it.toDouble(), position = null, read = null, url = "$url/$it")
        },
        customCover = null, favorite = null, link = null, movedTo = null, notes = null,
        snapshot = SyncSnapshot(author = null, cover = cover, status = null, title = url), source = "site", url = url,
    )
}
