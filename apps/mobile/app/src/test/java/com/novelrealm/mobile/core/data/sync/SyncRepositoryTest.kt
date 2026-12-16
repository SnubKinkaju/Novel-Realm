package com.novelrealm.mobile.core.data.sync

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.data.category.CategoryRepository
import com.novelrealm.mobile.core.data.category.NewCategory
import com.novelrealm.mobile.core.data.category.NovelCategoryRepository
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chapter.ChapterUpdate
import com.novelrealm.mobile.core.data.history.HISTORY_CLEAR_ALL
import com.novelrealm.mobile.core.data.history.HistoryRepository
import com.novelrealm.mobile.core.data.history.HistoryUpdate
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.novelrealm.mobile.core.database.Chapter as ChapterRow

class SyncRepositoryTest {

    private suspend fun DatabaseFixture.chapterRow(id: Long): ChapterRow =
        database.chapterQueries.getChapterById(id).awaitAsOne()

    private suspend fun DatabaseFixture.readChapter(): ChapterRow {
        val chapter = chapters(novel().id, 1).single()

        ChapterRepository(handler).update(ChapterUpdate(chapter.id) { read = true })
        database.chapterQueries.clearDirty(chapter.id, chapterRow(chapter.id).sync_version)

        return chapterRow(chapter.id)
    }

    @Test
    fun aNewerValueApplies() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.readChapter()

        SyncRepository(fixture.handler).applyPulled(listOf(
            PulledValue.ChapterRead(chapter.id, false, chapter.user_read_modified_at + 1),
        ))

        assertFalse(fixture.chapterRow(chapter.id).user_read)
        assertEquals(chapter.user_read_modified_at + 1, fixture.chapterRow(chapter.id).user_read_modified_at)
    }

    @Test
    fun anEqualStampWithAnotherValueApplies() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.readChapter()

        SyncRepository(fixture.handler).applyPulled(listOf(
            PulledValue.ChapterRead(chapter.id, false, chapter.user_read_modified_at),
        ))

        assertFalse(fixture.chapterRow(chapter.id).user_read)
    }

    @Test
    fun anOlderValueIsIgnored() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.readChapter()

        SyncRepository(fixture.handler).applyPulled(listOf(
            PulledValue.ChapterRead(chapter.id, false, chapter.user_read_modified_at - 1),
        ))

        assertTrue(fixture.chapterRow(chapter.id).user_read)
        assertEquals(chapter.user_read_modified_at, fixture.chapterRow(chapter.id).user_read_modified_at)
    }

    @Test
    fun aPullMarksNothingForThePushNorWakesTheSync() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val chapter = fixture.chapters(novel.id, 1).single()
        val signals = fixture.dirtySignals

        fixture.database.novelQueries.clearDirty(novel.id, 1)
        SyncRepository(fixture.handler).applyPulled(listOf(
            PulledValue.NovelNotes(novel.id, "From the tablet", 10_000_000_000_000),
            PulledValue.ChapterBookmark(chapter.id, true, 10_000_000_000_000),
            PulledValue.Position(chapter.id, ChapterPosition(5, 100), 10_000_000_000_000),
            PulledValue.HistoryReadAt(chapter.id, SEED_TIME, 10_000_000_000_000),
            PulledValue.Preference("library_sort", "title", 10_000_000_000_000),
        ))

        val database = fixture.database

        assertEquals(signals, fixture.dirtySignals)
        assertTrue(database.novelQueries.getDirtyNovels().awaitAsList().isEmpty())
        assertTrue(database.chapterQueries.getNovelIdsWithDirtyChapters().awaitAsList().isEmpty())
        assertTrue(database.chapter_positionQueries.getDirtyPositions().awaitAsList().isEmpty())
        assertTrue(database.historyQueries.getDirtyHistory().awaitAsList().isEmpty())
        assertTrue(database.synced_preferenceQueries.getDirtyPreferences().awaitAsList().isEmpty())
        assertEquals("From the tablet", NovelRepository(fixture.handler).getNovelById(novel.id).notes)
    }

    @Test
    fun theClockMovesPastEveryPulledStamp() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val pulled = fixture.profiles.current().hlc.last() + 3_600_000

        SyncRepository(fixture.handler).applyPulled(listOf(PulledValue.NovelNotes(novel.id, "Later", pulled)))

        assertTrue(fixture.handler.write { stamp } > pulled)
    }

    @Test
    fun anUnchangedPushedRowTakesTheServersLowerStamp() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val row = fixture.database.novelQueries.getNovelById(novel.id).awaitAsOne()

        SyncRepository(fixture.handler).applyEchoed(listOf(EchoedValue(
            PulledValue.NovelFavorite(novel.id, SEED_TIME, row.user_favorite_modified_at - 60_000),
            row.sync_version,
        )))

        val echoed = fixture.database.novelQueries.getNovelById(novel.id).awaitAsOne()

        assertEquals(row.user_favorite_modified_at - 60_000, echoed.user_favorite_modified_at)
    }

    @Test
    fun aRowChangedSinceItsPushKeepsItsValue() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val collected = fixture.database.novelQueries.getNovelById(novel.id).awaitAsOne()

        NovelRepository(fixture.handler).update(NovelUpdate(novel.id) { favoriteAt = null })
        SyncRepository(fixture.handler).applyEchoed(listOf(EchoedValue(
            PulledValue.NovelFavorite(novel.id, SEED_TIME, collected.user_favorite_modified_at),
            collected.sync_version,
        )))

        val row = fixture.database.novelQueries.getNovelById(novel.id).awaitAsOne()

        assertNull(row.user_favorite_at)
        assertTrue(row.sync_dirty)
    }

    @Test
    fun aMembershipThatArrivesBeforeItsCategoryWaitsInAHiddenPlaceholder() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val sync = SyncRepository(fixture.handler)
        val categories = CategoryRepository(fixture.handler)

        sync.applyPulled(listOf(PulledValue.Membership(novel.id, "shelf-uuid", true, 5)))

        assertEquals(listOf(0L), categories.getAll().map { it.id })
        assertTrue(NovelCategoryRepository(fixture.handler).getCategoriesByNovelId(novel.id).isEmpty())

        sync.applyPulled(listOf(PulledValue.CategoryName("shelf-uuid", "Summer", 6)))

        val ofNovel = NovelCategoryRepository(fixture.handler).getCategoriesByNovelId(novel.id)

        assertEquals(listOf("", "Summer"), categories.getAll().map { it.name })
        assertEquals(listOf("Summer"), ofNovel.map { it.name })
    }

    @Test
    fun aDeletedCategoryStaysDeletedWhateverComesAfter() = runTest {
        val fixture = DatabaseFixture.open()
        val categories = CategoryRepository(fixture.handler)

        categories.insert(NewCategory("Summer", 0))

        val uuid = categories.getAll().last().uuid
        val sync = SyncRepository(fixture.handler)

        sync.applyPulled(listOf(PulledValue.CategoryDeleted(uuid, 10)))
        sync.applyPulled(listOf(PulledValue.CategoryName(uuid, "Autumn", Long.MAX_VALUE / 2)))

        assertEquals(listOf(0L), categories.getAll().map { it.id })
    }

    @Test
    fun aClearOfAnotherDeviceRemovesEveryReadingStampedBeforeIt() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val history = HistoryRepository(fixture.handler)

        history.upsertHistory(HistoryUpdate(chapter.id, SEED_TIME, 1_000))
        SyncRepository(fixture.handler).applyHistoryClear(HISTORY_CLEAR_ALL, fixture.profiles.current().hlc.last() + 1)

        assertNull(history.getLastHistory())
        assertTrue(fixture.database.history_clearQueries.getDirtyClears().awaitAsList().isEmpty())
    }

    @Test
    fun theReadingTimeIsTheAccountsTotalPlusWhatThisDeviceHasNotSent() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val history = HistoryRepository(fixture.handler)

        history.upsertHistory(HistoryUpdate(chapter.id, SEED_TIME, 1_000))
        SyncRepository(fixture.handler).applyReadDuration(chapter.id, 50_000)

        assertEquals(51_000L, history.getTotalReadDuration())
    }

    @Test
    fun aResetMarksEveryStampedRowForThePush() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.readChapter()

        SyncRepository(fixture.handler).markStampedDirty()

        val dirtyNovels = fixture.database.chapterQueries.getNovelIdsWithDirtyChapters().awaitAsList()

        assertTrue(fixture.chapterRow(chapter.id).sync_dirty)
        assertEquals(listOf(chapter.novel_id), dirtyNovels)
    }
}
