package com.novelrealm.mobile.core.data.chapter

import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.core.database.novel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.novelrealm.mobile.core.database.Chapter as ChapterRow

class ChapterListRepositoryTest {

    private suspend fun DatabaseFixture.row(id: Long): ChapterRow =
        database.chapterQueries.getChapterById(id).awaitAsOne()

    @Test
    fun aChapterAnotherWriterStoredFirstIsSkipped() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val stored = fixture.chapters(novel.id, 2)

        val added = ChapterListRepository(fixture.handler).updateFromRemote(ChapterListChange(
            added = (1..3).map { networkChapter(novel.id, it) },
        ))

        assertEquals(listOf("/chapter/3"), added.map { it.url })
        assertEquals(3, ChapterRepository(fixture.handler).getChaptersByNovelId(novel.id).size)
        assertTrue(added.single().id !in stored.map { it.id })
    }

    @Test
    fun aChapterTheSiteDroppedKeepsItsMarksUntilAListNamesItAgain() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val repository = ChapterListRepository(fixture.handler)

        ChapterRepository(fixture.handler).update(ChapterUpdate(chapter.id) { read = true })
        repository.updateFromRemote(ChapterListChange(removedIds = listOf(chapter.id), removedAt = SEED_TIME))

        assertEquals(SEED_TIME, fixture.row(chapter.id).state_removed_at)
        assertTrue(fixture.row(chapter.id).user_read)

        repository.updateFromRemote(ChapterListChange(listedIds = listOf(chapter.id)))

        assertNull(fixture.row(chapter.id).state_removed_at)
    }

    @Test
    fun aCompleteListConfirmsAProvisionalChapter() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val repository = ChapterListRepository(fixture.handler)
        val provisional = repository.updateFromRemote(ChapterListChange(
            added = listOf(networkChapter(novel.id, 1).copy(provisional = true)),
        )).single()

        assertTrue(fixture.row(provisional.id).state_provisional)

        repository.updateFromRemote(ChapterListChange(listedIds = listOf(provisional.id)))

        assertFalse(fixture.row(provisional.id).state_provisional)
    }

    @Test
    fun aChapterWithoutMarksGoesForGood() = runTest {
        val fixture = DatabaseFixture.open()
        val chapters = fixture.chapters(fixture.novel().id, 2)

        ChapterListRepository(fixture.handler).updateFromRemote(ChapterListChange(deletedIds = listOf(chapters[0].id)))

        assertNull(ChapterRepository(fixture.handler).getChapterById(chapters[0].id))
    }

    @Test
    fun theSiteRenamesAChapterWithoutTouchingItsMarks() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()

        ChapterRepository(fixture.handler).update(ChapterUpdate(chapter.id) { bookmark = true })
        ChapterListRepository(fixture.handler).updateFromRemote(ChapterListChange(updated = listOf(ChapterRemoteUpdate(
            id = chapter.id,
            name = "Prologue",
            scanlator = null,
            chapterNumber = 0.0,
            dateUpload = SEED_TIME,
            sourceOrder = 9,
            memo = chapter.memo,
        ))))

        val row = fixture.row(chapter.id)

        assertEquals("Prologue", row.remote_name)
        assertEquals(9L, row.remote_order)
        assertEquals(SEED_TIME, row.remote_date_upload)
        assertTrue(row.user_bookmark)
    }

    @Test
    fun aCarryOverKeepsTheStampsOfTheMarksAndTellsTheSync() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val signals = fixture.dirtySignals

        ChapterListRepository(fixture.handler).carryOver(chapter.id, CarriedMarks(true, 1_000, true, 2_000))

        val row = fixture.row(chapter.id)

        assertEquals(1_000L, row.user_read_modified_at)
        assertEquals(2_000L, row.user_bookmark_modified_at)
        assertTrue(row.sync_dirty)
        assertEquals(signals + 1, fixture.dirtySignals)
    }

    @Test
    fun theNumberOfBlocksOfADownloadedTextIsKept() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()

        ChapterListRepository(fixture.handler).setBlockCount(chapter.id, 140)

        assertEquals(140L, fixture.row(chapter.id).state_block_count)
        assertFalse(fixture.row(chapter.id).sync_dirty)
    }
}
