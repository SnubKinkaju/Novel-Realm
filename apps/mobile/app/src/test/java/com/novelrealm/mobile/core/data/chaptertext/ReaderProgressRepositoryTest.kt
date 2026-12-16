package com.novelrealm.mobile.core.data.chaptertext

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterListRepository
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chapter.PositionRepository
import com.novelrealm.mobile.core.data.chaptermark.FinishChapter
import com.novelrealm.mobile.core.data.chaptermark.UpdateChapter
import com.novelrealm.mobile.core.data.history.HistoryRepository
import com.novelrealm.mobile.core.data.history.UpsertHistory
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.syncprofile.ProfileWrites
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.settings.BasePreferences
import com.novelrealm.mobile.core.preference.settings.DownloadPreferences
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderProgressRepositoryTest {

    private object NoDownloads : ReaderDownloads {
        override suspend fun cancelQueued(chapterId: Long) = false

        override suspend fun queueFirst(chapterId: Long) = Unit

        override suspend fun downloadAhead(novel: Novel, current: Chapter, next: Chapter) = Unit

        override suspend fun deleteAfterRead(novel: Novel, chapters: List<Chapter>, finished: Chapter) = Unit

        override suspend fun deletePending() = Unit
    }

    @Test
    fun theWritesRunOnTheQueueOfTheProfileInTheOrderTheyWereAsked() = runTest {
        val fixture = DatabaseFixture.open()
        val handler = fixture.handler
        val chapters = ChapterRepository(handler)
        val store = InMemoryPreferenceStore()
        val repository = ReaderProgressRepository(
            ProfileWrites(fixture.profiles, backgroundScope),
            ProgressWrites(PositionRepository(handler), FinishChapter(chapters), UpdateChapter(chapters),
                UpsertHistory(HistoryRepository(handler)), ChapterListRepository(handler)),
            ProgressPreferences(BasePreferences(store), LibraryPreferences(store), DownloadPreferences(store)),
            NoDownloads,
        )

        val done = mutableListOf<Int>()

        repository.launch { done += 1 }
        repository.launch { done += 2 }

        assertEquals(emptyList<Int>(), done)

        runCurrent()

        assertEquals(listOf(1, 2), done)
    }
}
