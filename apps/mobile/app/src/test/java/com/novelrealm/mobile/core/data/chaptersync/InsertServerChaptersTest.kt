package com.novelrealm.mobile.core.data.chaptersync

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import com.novelrealm.mobile.core.data.chapter.ChapterListChange
import com.novelrealm.mobile.core.data.source.PagedSource
import com.novelrealm.mobile.core.data.source.siteChapters
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.FAVORITE_TIME
import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun serverChapter(number: Int, reportedAt: Instant = FLOW_START, url: String = "/chapter/$number") =
    ServerChapter(url, "Server chapter $number", number.toDouble(), 1_000L + number, number.toLong(), reportedAt)

class InsertServerChaptersTest {

    @Test
    fun aStoredChapterOnlyLearnsItsServerId() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.listedBefore(harness.fixture.novel())
        val stored = harness.fixture.chapters(novel.id, 3)
        val before = harness.rows(novel.id)

        val announced = harness.insertServerChapters.await(novel.id, (1..3).map { serverChapter(it) })
        val after = harness.rows(novel.id)

        assertEquals(emptyList<Any>(), announced)
        assertEquals(before.mapValues { it.value.remote_name }, after.mapValues { it.value.remote_name })
        assertEquals(before.mapValues { it.value.remote_order }, after.mapValues { it.value.remote_order })

        stored.forEachIndexed { index, chapter ->
            val link = harness.fixture.database.chapter_linkQueries.getLink(chapter.id).awaitAsOneOrNull()

            assertEquals(1_001L + index, link?.server_chapter_id)
        }
    }

    @Test
    fun aChapterTheSiteDroppedStaysDropped() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.listedBefore(harness.fixture.novel())
        val dropped = harness.fixture.chapters(novel.id, 2).last()

        harness.chapterList.updateFromRemote(ChapterListChange(removedIds = listOf(dropped.id), removedAt = SEED_TIME))
        harness.insertServerChapters.await(novel.id, listOf(serverChapter(2)))

        assertEquals(SEED_TIME, harness.rows(novel.id).getValue("/chapter/2").state_removed_at)
    }

    @Test
    fun onlyTheChaptersFoundAfterTheLastCompleteListAreAddedAndAnnounced() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.listedBefore(harness.fixture.novel())
        val older = serverChapter(4, reportedAt = SEED_TIME - 1.hours)
        val newer = serverChapter(5, reportedAt = SEED_TIME + 1.hours)

        val announced = harness.insertServerChapters.await(novel.id, listOf(older, newer))
        val rows = harness.rows(novel.id)

        assertNull(rows["/chapter/4"])
        assertTrue(rows.getValue("/chapter/5").state_provisional)
        assertEquals(listOf("/chapter/5"), announced.map { it.url })
    }

    @Test
    fun aNovelNeverListedTakesTheServersChaptersAsItsBackCatalogue() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.fixture.novel()

        val announced = harness.insertServerChapters.await(novel.id, (1..5).map { serverChapter(it) })
        val rows = harness.rows(novel.id).values

        assertEquals(emptyList<Any>(), announced)
        assertEquals(5, rows.size)
        assertTrue(rows.all { it.state_provisional && it.state_date_fetch < FAVORITE_TIME })
        assertEquals((1..5).map { "/chapter/$it" }, rows.sortedByDescending { it.remote_order }.map { it.remote_url })
    }

    @Test
    fun aSiteListAndTheServersListWrittenAtOnceLoseNoChapter() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.listedBefore(harness.fixture.novel())
        val source = PagedSource(siteChapters(1..40).chunked(10)).apply { pageMillis = 1 }
        val server = (31..40).map { serverChapter(it, reportedAt = FLOW_START) }

        val site = async { harness.list(novel, source) }
        val fromServer = async { harness.insertServerChapters.await(novel.id, server) }

        site.await()
        fromServer.await()

        val rows = harness.rows(novel.id)

        val links = (31..40).map { number ->
            harness.fixture.database.chapter_linkQueries.getLink(rows.getValue("/chapter/$number").id)
                .awaitAsOneOrNull()?.server_chapter_id
        }

        assertEquals((1..40).map { "/chapter/$it" }.toSet(), rows.keys)
        assertTrue(rows.values.none { it.state_provisional })
        assertEquals((31..40).map { 1_000L + it }, links)
    }
}
