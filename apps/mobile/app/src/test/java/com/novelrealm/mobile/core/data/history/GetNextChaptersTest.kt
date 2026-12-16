package com.novelrealm.mobile.core.data.history

import com.novelrealm.mobile.core.data.chapter.ChapterListChange
import com.novelrealm.mobile.core.data.chapter.ChapterListRepository
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chapterlookup.GetChaptersByNovelId
import com.novelrealm.mobile.core.data.novellookup.GetNovel
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.core.database.novel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val COUNT = 5

class GetNextChaptersTest {

    /** A novel of five chapters listed as a site lists them, the newest first, with the first two read. */
    private suspend fun DatabaseFixture.readingNovel(): Pair<Long, List<Long>> {
        val novelId = novel().id
        val added = ChapterListRepository(handler).updateFromRemote(ChapterListChange(added = (1..COUNT).map {
            networkChapter(novelId, it).copy(sourceOrder = (COUNT - it).toLong())
        }))

        val ids = added.sortedBy { it.chapterNumber }.map { it.id }

        ChapterRepository(handler).setRead(ids.take(2), read = true)

        return novelId to ids
    }

    private fun getNextChapters(fixture: DatabaseFixture): GetNextChapters {
        val chapters = ChapterRepository(fixture.handler)

        return GetNextChapters(GetChaptersByNovelId(chapters), GetNovel(NovelRepository(fixture.handler)),
            HistoryRepository(fixture.handler))
    }

    @Test
    fun theNextChaptersStartFromTheLastOneRead() = runTest {
        val fixture = DatabaseFixture.open()
        val (_, ids) = fixture.readingNovel()

        HistoryRepository(fixture.handler).upsertHistory(HistoryUpdate(ids[2], SEED_TIME, 60))

        assertEquals(ids.drop(2), getNextChapters(fixture).await().map { it.id })
    }

    @Test
    fun aChapterReadThroughGivesWayToTheOneAfterIt() = runTest {
        val fixture = DatabaseFixture.open()
        val (novelId, ids) = fixture.readingNovel()

        val next = getNextChapters(fixture).await(novelId, fromChapterId = ids[1], onlyUnread = false)

        assertEquals(ids.drop(2), next.map { it.id })
    }

    @Test
    fun onlyTheUnreadChaptersAreNext() = runTest {
        val fixture = DatabaseFixture.open()
        val (novelId, ids) = fixture.readingNovel()

        assertEquals(ids.drop(2), getNextChapters(fixture).await(novelId).map { it.id })
    }
}
