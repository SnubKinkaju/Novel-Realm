package com.novelrealm.mobile.core.data.history

import app.cash.sqldelight.async.coroutines.awaitAsList
import com.novelrealm.mobile.core.data.sourcedb.SourceRepository
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import com.novelrealm.mobile.core.database.profile.ProfileKey
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun at(minutes: Int): Instant = SEED_TIME + minutes.minutes

class HistoryRepositoryTest {

    @Test
    fun historyShowsTheLastChapterReadOfEachNovelNewestFirst() = runTest {
        val fixture = DatabaseFixture.open()
        val river = fixture.chapters(fixture.novel("River").id, 2)
        val mountain = fixture.chapters(fixture.novel("Mountain").id, 1)
        val history = HistoryRepository(fixture.handler)

        history.upsertHistory(HistoryUpdate(river[0].id, at(1), 1_000))
        history.upsertHistory(HistoryUpdate(mountain[0].id, at(2), 1_000))
        history.upsertHistory(HistoryUpdate(river[1].id, at(3), 1_000))

        val entries = history.getHistory("").first()

        assertEquals(listOf(river[1].id, mountain[0].id), entries.map { it.chapterId })
        assertEquals(listOf("Mountain"), history.getHistory("mount").first().map { it.title })
        assertEquals(river[1].id, history.getLastHistory()?.chapterId)
    }

    @Test
    fun eachSessionAddsItsDurationToTheChapter() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val history = HistoryRepository(fixture.handler)

        history.upsertHistory(HistoryUpdate(chapter.id, at(1), 1_000))
        history.upsertHistory(HistoryUpdate(chapter.id, at(2), 2_500))

        val stored = history.getHistoryByNovelId(chapter.novelId).single()

        assertEquals(3_500L, stored.readDuration)
        assertEquals(at(2), stored.readAt)
        assertEquals(3_500L, history.getTotalReadDuration())
        assertEquals(listOf(stored), history.getHistoryByNovelIds(listOf(chapter.novelId))[chapter.novelId])
    }

    @Test
    fun aRemovedReadingStaysAsAStampedTombstoneUntilPushedAndOld() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val history = HistoryRepository(fixture.handler)

        history.upsertHistory(HistoryUpdate(chapter.id, at(1), 1_000))
        history.resetHistory(history.getHistoryByNovelId(chapter.novelId).single().id)

        assertNull(history.getLastHistory())
        assertNull(history.getHistoryByNovelId(chapter.novelId).single().readAt)

        val later = Instant.fromEpochMilliseconds(Long.MAX_VALUE / 2)
        val queries = fixture.database.historyQueries

        history.deleteResetHistory(later)

        assertEquals(1, history.getHistoryByNovelId(chapter.novelId).size)

        queries.getDirtyHistory().awaitAsList().forEach { queries.clearDirty(it.id, it.sync_version) }
        history.deleteResetHistory(later)

        assertTrue(history.getHistoryByNovelId(chapter.novelId).isEmpty())
    }

    @Test
    fun clearingANovelRecordsItsFamilyAndAddressForTheOtherDevices() = runTest {
        val fixture = DatabaseFixture.open()
        val sourceId = SourceRepository(fixture.handler).ensureSource("royalroad")
        val novel = fixture.novel(sourceId = sourceId)
        val chapter = fixture.chapters(novel.id, 1).single()
        val history = HistoryRepository(fixture.handler)

        history.upsertHistory(HistoryUpdate(chapter.id, at(1), 1_000))
        history.resetHistoryByNovelId(novel.id)

        val clears = fixture.database.history_clearQueries.getDirtyClears().awaitAsList()

        assertNull(history.getLastHistory())
        assertEquals(listOf("royalroad|${novel.url}"), clears.map { it.scope })
    }

    @Test
    fun clearingEverythingRecordsOneClear() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val history = HistoryRepository(fixture.handler)

        history.upsertHistory(HistoryUpdate(chapter.id, at(1), 1_000))
        history.deleteAllHistory()

        assertNull(history.getLastHistory())

        val clears = fixture.database.history_clearQueries.getAll().awaitAsList()

        assertEquals(listOf(HISTORY_CLEAR_ALL), clears.map { it.scope })
    }

    @Test
    fun aClearMadeSignedOutStaysOnThePhone() = runTest {
        val fixture = DatabaseFixture.open(ProfileKey.Local)
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val history = HistoryRepository(fixture.handler)

        history.upsertHistory(HistoryUpdate(chapter.id, at(1), 1_000))
        history.deleteAllHistory()

        assertNull(history.getLastHistory())
        assertTrue(fixture.database.history_clearQueries.getAll().awaitAsList().isEmpty())
    }
}
