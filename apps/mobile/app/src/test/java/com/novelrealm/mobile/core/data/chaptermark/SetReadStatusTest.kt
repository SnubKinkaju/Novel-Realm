package com.novelrealm.mobile.core.data.chaptermark

import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chapter.PositionRepository
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SetReadStatusTest {

    @Test
    fun markingAChapterUnreadTakesItBackToItsStart() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val chapters = ChapterRepository(fixture.handler)
        val positions = PositionRepository(fixture.handler)

        positions.setPosition(chapter.id, ChapterPosition(12, 340))
        chapters.setRead(listOf(chapter.id), read = true)

        val stamped = fixture.database.chapter_positionQueries.getPosition(chapter.id).awaitAsOne().modified_at
        val read = chapters.getChaptersByNovelId(chapter.novelId)
        val result = SetReadStatus(chapters).await(read = false, chapters = read)
        val row = fixture.database.chapter_positionQueries.getPosition(chapter.id).awaitAsOne()

        assertEquals(SetReadStatus.Result.Success, result)
        assertEquals(ChapterPosition.START, positions.getPosition(chapter.id))
        assertTrue(row.sync_dirty && row.modified_at > stamped)
    }

    @Test
    fun theDownloadsHearOfTheChaptersMarkedReadAndOnlyOfThose() = runTest {
        val fixture = DatabaseFixture.open()
        val chapters = ChapterRepository(fixture.handler)
        val stored = fixture.chapters(fixture.novel().id, 3)
        val heard = mutableListOf<Long>()

        chapters.setRead(listOf(stored[0].id), read = true)

        val setReadStatus = SetReadStatus(chapters) { marked -> marked.filter { it.read }.mapTo(heard) { it.id } }

        setReadStatus.await(read = true, chapters = chapters.getChaptersByNovelId(stored[0].novelId))
        setReadStatus.await(read = false, chapters = chapters.getChaptersByNovelId(stored[0].novelId))

        assertEquals(listOf(stored[1].id, stored[2].id), heard.sorted())
    }

    @Test
    fun aMarkThatChangesNothingWritesNothing() = runTest {
        val fixture = DatabaseFixture.open()
        val chapters = ChapterRepository(fixture.handler)
        val stored = fixture.chapters(fixture.novel().id, 3)

        chapters.setRead(stored.map { it.id }, read = true)

        val before = fixture.driver.statementsOf("UPDATE chapter")
        val read = chapters.getChaptersByNovelId(stored[0].novelId)
        val result = SetReadStatus(chapters).await(read = true, chapters = read)

        assertEquals(SetReadStatus.Result.NoChapters, result)
        assertEquals(before, fixture.driver.statementsOf("UPDATE chapter"))
    }

    @Test
    fun allChaptersOfALongNovelAreMarkedInOneStatement() = runTest {
        val fixture = DatabaseFixture.open()
        val chapters = ChapterRepository(fixture.handler)
        val novelId = fixture.novel().id

        fixture.chapters(novelId, 1_432)

        val before = fixture.driver.statementsOf("UPDATE chapter")

        SetReadStatus(chapters).await(novelId, read = true)

        assertEquals(1, fixture.driver.statementsOf("UPDATE chapter") - before)
        assertTrue(chapters.getChaptersByNovelId(novelId).all { it.read })
    }
}
