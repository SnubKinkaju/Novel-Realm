package com.novelrealm.mobile.core.data.chapter

import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.novelrealm.mobile.core.database.Chapter as ChapterRow

class ChapterRepositoryTest {

    private suspend fun DatabaseFixture.row(id: Long): ChapterRow =
        database.chapterQueries.getChapterById(id).awaitAsOne()

    @Test
    fun theFunnelStampsAndMarksOnlyTheGroupsItSets() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()

        ChapterRepository(fixture.handler).update(ChapterUpdate(chapter.id) {
            read = true
            finishedAt = SEED_TIME
        })

        val row = fixture.row(chapter.id)
        val stamp = fixture.profiles.current().hlc.last()

        assertEquals(stamp, row.user_read_modified_at)
        assertEquals(stamp, row.user_finished_modified_at)
        assertEquals(0L, row.user_bookmark_modified_at)
        assertTrue(row.user_read)
        assertTrue(row.sync_dirty)
        assertEquals(1L, row.sync_version)
    }

    @Test
    fun aNewFetchDateAloneMarksNothingForTheSync() = runTest {
        val fixture = DatabaseFixture.open()
        val chapter = fixture.chapters(fixture.novel().id, 1).single()
        val fetched = Instant.fromEpochMilliseconds(SEED_TIME.toEpochMilliseconds() + 1)

        ChapterRepository(fixture.handler).update(ChapterUpdate(chapter.id) { dateFetch = fetched })

        assertFalse(fixture.row(chapter.id).sync_dirty)
        assertEquals(fetched, fixture.row(chapter.id).state_date_fetch)
    }

    @Test
    fun markingManyChaptersReadIsOneStatementUnderOneStamp() = runTest {
        val fixture = DatabaseFixture.open()
        val chapters = fixture.chapters(fixture.novel().id, 5)
        val before = fixture.driver.statementsOf("UPDATE chapter")

        ChapterRepository(fixture.handler).setRead(chapters.map { it.id }, read = true)

        val stamps = chapters.map { fixture.row(it.id).user_read_modified_at }.toSet()

        assertEquals(before + 1, fixture.driver.statementsOf("UPDATE chapter"))
        assertEquals(setOf(fixture.profiles.current().hlc.last()), stamps)
    }

    @Test
    fun theNovelShowsTheChaptersTheSiteStillListsWithHowFarEachWasRead() = runTest {
        val fixture = DatabaseFixture.open()
        val chapters = fixture.chapters(fixture.novel().id, 3)
        val repository = ChapterRepository(fixture.handler)

        PositionRepository(fixture.handler).setPosition(chapters[0].id, ChapterPosition(12, 4_000))
        ChapterListRepository(fixture.handler).updateFromRemote(
            ChapterListChange(removedIds = listOf(chapters[2].id), removedAt = SEED_TIME),
        )

        val listed = repository.getChaptersByNovelId(chapters[0].novelId)

        assertEquals(chapters.take(2).map { it.id }, listed.map { it.id }.sorted())
        assertEquals(ChapterPosition(12, 4_000), listed.first { it.id == chapters[0].id }.position)
        assertEquals(ChapterPosition.START, listed.first { it.id == chapters[1].id }.position)
    }

    @Test
    fun theSummaryCountsTheListedChaptersAndTheirHighestNumber() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()

        fixture.chapters(novel.id, 4)

        assertEquals(ChapterSummary(4, 4.0), ChapterRepository(fixture.handler).getChapterSummaryByNovelId(novel.id))
    }

    @Test
    fun theBookmarkedChaptersAreThoseTheMemberMarked() = runTest {
        val fixture = DatabaseFixture.open()
        val chapters = fixture.chapters(fixture.novel().id, 3)
        val repository = ChapterRepository(fixture.handler)

        repository.update(ChapterUpdate(chapters[1].id) { bookmark = true })

        val bookmarked = repository.getBookmarkedChaptersByNovelId(chapters[1].novelId)

        assertEquals(listOf(chapters[1].id), bookmarked.map { it.id })
    }

    @Test
    fun aChapterIsFoundByItsIdOrItsAddress() = runTest {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel()
        val other = fixture.novel("Another")
        val chapter = fixture.chapters(novel.id, 1).single()
        val repository = ChapterRepository(fixture.handler)

        fixture.chapters(other.id, 1)

        assertEquals(chapter, repository.getChapterById(chapter.id))
        assertEquals(chapter.id, repository.getChapterByUrlAndNovelId(chapter.url, novel.id)?.id)
        assertNull(repository.getChapterById(-5))
        assertEquals(setOf(novel.id, other.id), repository.getChaptersByNovelIds(listOf(novel.id, other.id)).keys)
    }
}
