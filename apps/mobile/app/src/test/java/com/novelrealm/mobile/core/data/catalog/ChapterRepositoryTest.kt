package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.chaptertext.chapterText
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
    private val listsRequested = mutableListOf<Long>()
    private val downloaded = Chapters.take(2).map { it.id }.toSet()
    private var listFails = false
    private var listFailure: Exception = IOException("offline")

    private val api = FakeChapterApi().apply {
        onFindAllByNovel = { novelId ->
            listsRequested += novelId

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
        override suspend fun chapter(chapterId: Long): ChapterText? =
            chapterText(Chapters.first { it.id == chapterId }, "Sur l’appareil").takeIf { chapterId in downloaded }

        override suspend fun chapters(novelId: Long): List<ChapterResponse> = Chapters.take(2)

        override suspend fun novel(novelId: Long): NovelDetailResponse? = null
    }

    @Test
    fun aChapterTheDeviceKeepsOpensWithoutAskingForTheListOfItsNovel() = runTest {
        val texts = object : ChapterTextSource {
            override suspend fun text(chapterId: Long, chapter: ChapterResponse?): ApiResult<ChapterText> =
                error("A kept text is read from the device")

            override suspend fun kept(chapterId: Long, chapter: ChapterResponse?): ChapterText? =
                Chapters[2].takeIf { it.id == chapterId }?.let { chapterText(it, "En cache") }
        }

        val opened = ChapterRepository(api, texts = texts).getChapter(NOVEL_ID, Chapters[2].id) as ApiResult.Success

        assertEquals("En cache", opened.data.content)
        assertEquals(emptyList<Long>(), listsRequested)
    }

    @Test
    fun aChapterReadSinceTheTapOpensWithoutTheListOrASecondReadAndIsKept() = runTest {
        val kept = mutableListOf<String>()
        val texts = object : ChapterTextSource {
            override suspend fun text(chapterId: Long, chapter: ChapterResponse?): ApiResult<ChapterText> =
                error("The text read since the tap is not read again")

            override fun keep(text: ChapterText) {
                kept += text.content
            }
        }

        val repository = ChapterRepository(api, texts = texts)
        val content = CompletableDeferred<String?>()

        repository.expect(Chapters[0].id, content) { chapterText(Chapters[0], it) }

        val opening = async { repository.getChapter(NOVEL_ID, Chapters[0].id) }

        runCurrent()
        content.complete("Lu depuis le site")

        assertEquals("Lu depuis le site", (opening.await() as ApiResult.Success).data.content)
        assertEquals(emptyList<Long>(), listsRequested)
        assertEquals(listOf("Lu depuis le site"), kept)
    }

    @Test
    fun aChapterWhoseReadSinceTheTapFailedIsReadAsUsual() = runTest {
        val failed = CompletableDeferred<String?>().apply { complete(null) }

        repository.expect(Chapters[0].id, failed) { chapterText(Chapters[0], it) }

        val opened = repository.getChapter(NOVEL_ID, Chapters[0].id)

        assertTrue(opened is ApiResult.Success)
        assertEquals(listOf(Chapters[0].id), requested)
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
        repository.prefetch(NOVEL_ID, Chapters[1].id)
        repository.prefetch(NOVEL_ID, Chapters[1].id)

        val opened = repository.getChapter(NOVEL_ID, Chapters[1].id)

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

        val prefetch = launch { repository.prefetch(NOVEL_ID, Chapters[2].id) }
        runCurrent()

        val opening = async { repository.getChapter(NOVEL_ID, Chapters[2].id) }
        runCurrent()
        slow.complete(Unit)
        prefetch.join()

        assertTrue(opening.await() is ApiResult.Success)
        assertEquals(listOf(Chapters[2].id), requested)
    }

    @Test
    fun onlyTheLastThreeChaptersStayInMemory() = runTest {
        Chapters.take(4).forEach { repository.getChapter(NOVEL_ID, it.id) }

        repository.getChapter(NOVEL_ID, Chapters[3].id)
        repository.getChapter(NOVEL_ID, Chapters[0].id)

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

    @Test
    fun theTextIsReadWithWhatTheListOfItsNovelSaysOfTheChapter() = runTest {
        val asked = mutableListOf<ChapterResponse?>()
        val texts = ChapterTextSource { id, chapter ->
            asked += chapter
            ApiResult.Success(chapterText(Chapters.first { it.id == id }, "Du site"))
        }

        val opened = ChapterRepository(api, texts = texts).getChapter(NOVEL_ID, Chapters[3].id)

        assertEquals("Du site", (opened as ApiResult.Success).data.content)
        assertEquals(listOf<ChapterResponse?>(Chapters[3]), asked)
    }

    @Test
    fun aChapterOpenedWhileTheListLoadsWaitsForThatListRatherThanAskingAgain() = runTest {
        val slow = CompletableDeferred<Unit>()
        api.onFindAllByNovel = { novelId ->
            listsRequested += novelId
            slow.await()
            Chapters
        }

        val list = async { repository.getChapters(NOVEL_ID) }
        runCurrent()

        val opening = async { repository.getChapter(NOVEL_ID, Chapters[2].id) }
        runCurrent()
        slow.complete(Unit)

        assertTrue(list.await() is ApiResult.Success)
        assertTrue(opening.await() is ApiResult.Success)
        assertEquals(listOf(NOVEL_ID), listsRequested)
    }

    @Test
    fun theChapterOfTheResumeBarIsPreparedFromWhatTheDeviceKeepsWithoutReadingItsSite() = runTest {
        val marked = mutableListOf<Long>()
        val shaped = mutableListOf<Long>()
        val preparation = object : ChapterPreparation {
            override suspend fun fetchMarks(chapterId: Long) {
                marked += chapterId
            }

            override fun shapeText(chapterId: Long, content: String, percent: Int) {
                shaped += chapterId
            }

            override suspend fun hashText(chapterId: Long, content: String) = Unit
        }

        val texts = object : ChapterTextSource {
            override suspend fun text(chapterId: Long, chapter: ChapterResponse?): ApiResult<ChapterText> =
                error("No site is read before the member opens the chapter")

            override suspend fun kept(chapterId: Long, chapter: ChapterResponse?): ChapterText? =
                Chapters[3].takeIf { it.id == chapterId }?.let { chapterText(it, "En cache") }
        }

        val repository = ChapterRepository(api, preparation = preparation, texts = texts)
        repository.getChapters(NOVEL_ID)

        repository.prepare(NOVEL_ID, Chapters[3].id, 0, keptOnly = true)
        repository.prepare(NOVEL_ID, Chapters[4].id, 0, keptOnly = true)

        assertEquals(listOf(Chapters[3].id, Chapters[4].id), marked)
        assertEquals(listOf(Chapters[3].id), shaped)
        assertEquals("En cache", (repository.getChapter(NOVEL_ID, Chapters[3].id) as ApiResult.Success).data.content)
        assertEquals(emptyList<Long>(), requested)
    }

    @Test
    fun aDownloadedChapterIsReadFromTheDeviceRatherThanFromItsSource() = runTest {
        val texts = ChapterTextSource { _, _ -> error("The device has the chapter") }

        val opened = ChapterRepository(api, downloads, texts = texts).getChapter(NOVEL_ID, Chapters[0].id)

        assertEquals("Sur l’appareil", (opened as ApiResult.Success).data.content)
        assertEquals(emptyList<Long>(), listsRequested)
    }
}
