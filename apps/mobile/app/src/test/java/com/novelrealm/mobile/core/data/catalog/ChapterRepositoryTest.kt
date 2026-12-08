package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.offline.OfflineShelf
import com.novelrealm.mobile.core.network.ApiErrorKind
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private const val NOVEL_ID = 7L

private val Chapters = (1..5).map { chapterResponse(id = 30L + it, novelId = NOVEL_ID, chapterNumber = it) }

class ChapterRepositoryTest {

    private val requested = mutableListOf<Long>()
    private var listFails = false
    private var listFailure: Exception = IOException("offline")

    private val api = FakeChapterApi().apply {
        onFindAllByNovel = {
            if (listFails) throw listFailure
            Chapters
        }

        onFindById = { id ->
            requested += id
            chapterDetailResponse(Chapters.first { it.id == id })
        }
    }

    private val repository = ChapterRepository(api)

    /** A device that downloaded the first two chapters of the novel. */
    private val downloads = object : OfflineShelf {
        override suspend fun chapter(chapterId: Long): ChapterDetailResponse? = null

        override suspend fun chapters(novelId: Long): List<ChapterResponse> = Chapters.take(2)

        override suspend fun novel(novelId: Long): NovelDetailResponse? = null
    }

    @Test
    fun theLastListFetchedIsRememberedForTheNovel() = runTest {
        assertNull(repository.cachedChapters(NOVEL_ID))

        repository.getChapters(NOVEL_ID)

        assertEquals(Chapters, repository.cachedChapters(NOVEL_ID))
    }

    @Test
    fun theListComesInReadingOrderWhateverOrderTheServerSendsItIn() = runTest {
        api.onFindAllByNovel = { Chapters.reversed() }

        val result = repository.getChapters(NOVEL_ID)

        assertEquals(Chapters, (result as ApiResult.Success).data)
        assertEquals(Chapters, repository.cachedChapters(NOVEL_ID))
    }

    @Test
    fun aFailedListLeavesNothingRemembered() = runTest {
        listFails = true

        repository.getChapters(NOVEL_ID)

        assertNull(repository.cachedChapters(NOVEL_ID))
    }

    @Test
    fun aPrefetchedChapterOpensWithoutASecondRequest() = runTest {
        repository.prefetch(Chapters[1].id)
        repository.prefetch(Chapters[1].id)

        val opened = repository.getChapter(Chapters[1].id)

        assertTrue(opened is ApiResult.Success)
        assertEquals(listOf(Chapters[1].id), requested)
    }

    @Test
    fun aChapterOpenedWhileItIsFetchedAheadWaitsForThatRequestRatherThanSendingAnother() = runTest {
        val slow = CompletableDeferred<Unit>()
        api.onFindById = { id ->
            requested += id
            slow.await()
            chapterDetailResponse(Chapters.first { it.id == id })
        }

        val prefetch = launch { repository.prefetch(Chapters[2].id) }
        runCurrent()

        val opening = async { repository.getChapter(Chapters[2].id) }
        runCurrent()
        slow.complete(Unit)
        prefetch.join()

        assertTrue(opening.await() is ApiResult.Success)
        assertEquals(listOf(Chapters[2].id), requested)
    }

    @Test
    fun onlyTheLastThreeChaptersStayInMemory() = runTest {
        Chapters.take(4).forEach { repository.getChapter(it.id) }

        repository.getChapter(Chapters[3].id)
        repository.getChapter(Chapters[0].id)

        assertEquals(Chapters.take(4).map { it.id } + Chapters[0].id, requested)
    }

    @Test
    fun anUnreachableServerListsTheDownloadedChapters() = runTest {
        listFails = true

        val result = ChapterRepository(api, downloads).getChapters(NOVEL_ID)

        assertEquals(Chapters.take(2), (result as ApiResult.Success).data)
    }

    @Test
    fun aListThatDoesNotDecodeKeepsItsErrorDespiteTheDownloads() = runTest {
        listFails = true
        listFailure = SerializationException("older contract")

        val result = ChapterRepository(api, downloads).getChapters(NOVEL_ID)

        assertEquals(ApiErrorKind.Decode, (result as ApiResult.Error).kind)
    }
}
