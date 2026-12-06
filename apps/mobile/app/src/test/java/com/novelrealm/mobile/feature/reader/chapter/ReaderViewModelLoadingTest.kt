package com.novelrealm.mobile.feature.reader.chapter

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.chapteractivity.ChapterActivityRepository
import com.novelrealm.mobile.core.data.notification.FakeNotificationApi
import com.novelrealm.mobile.core.data.notification.notificationRepository
import com.novelrealm.mobile.core.data.passage.FakePassageActivityApi
import com.novelrealm.mobile.core.data.passage.FakePassageCommentApi
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.reading.chapterProgress
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 5L
private const val SAVED_PERCENT = 40

private val First = chapterResponse(id = 21L, novelId = NOVEL_ID, chapterNumber = 1)
private val Second = chapterResponse(id = 22L, novelId = NOVEL_ID, chapterNumber = 2)
private val Third = chapterResponse(id = 23L, novelId = NOVEL_ID, chapterNumber = 3)

class ReaderViewModelLoadingTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val listRequests = mutableListOf<Long>()
    private val chapterRequests = mutableListOf<Long>()
    private var listGate: CompletableDeferred<Unit>? = null
    private var chapterGate: CompletableDeferred<Unit>? = null
    private var progressGate: CompletableDeferred<Unit>? = null
    private var chapters = listOf(Third, First, Second)
    private var offline = false

    private val chapterApi = FakeChapterApi().apply {
        onFindAllByNovel = { novelId ->
            listRequests += novelId
            listGate?.await()
            chapters
        }

        onFindById = { id ->
            chapterRequests += id
            chapterGate?.await()

            if (offline) throw IOException("offline")
            chapterDetailResponse(chapters.first { it.id == id }, content = "Texte $id")
        }
    }

    private var progress = emptyList<ChapterProgressResponse>()

    private val progressApi = FakeChapterProgressApi().apply {
        onNovelProgress = {
            progressGate?.await()

            if (offline) throw IOException("offline")
            progress
        }
    }

    private val repository = ChapterRepository(chapterApi)

    @Test
    fun theChapterIsFetchedWithoutWaitingForTheChapterList() = runTest {
        listGate = CompletableDeferred()
        progress = listOf(chapterProgress(chapterId = Second.id, scrollPosition = SAVED_PERCENT))

        val reader = readerViewModel(Second.id)

        val opened = reader.uiState.value
        assertEquals(Second.id, opened.chapter?.id)
        assertEquals(SAVED_PERCENT, opened.initialPercent)
        assertNull(opened.nextChapter)
        listGate?.complete(Unit)
        assertEquals(First, reader.uiState.value.previousChapter)
        assertEquals(Third, reader.uiState.value.nextChapter)
    }

    @Test
    fun theChapterWaitsForTheSavedProgressToResumeWhereTheReaderStopped() = runTest {
        progressGate = CompletableDeferred()
        progress = listOf(chapterProgress(chapterId = First.id, scrollPosition = SAVED_PERCENT))

        val reader = readerViewModel(First.id)

        assertTrue(reader.uiState.value.isLoading)
        assertEquals(listOf(First.id), chapterRequests)
        progressGate?.complete(Unit)
        assertFalse(reader.uiState.value.isLoading)
        assertEquals(SAVED_PERCENT, reader.uiState.value.initialPercent)
    }

    @Test
    fun aReaderOpenedFromTheNovelPageReusesTheListItFetched() = runTest {
        repository.orderedChapters(NOVEL_ID)

        val reader = readerViewModel(Second.id)

        assertEquals(listOf(NOVEL_ID), listRequests)
        assertEquals(Third, reader.uiState.value.nextChapter)
    }

    @Test
    fun aRememberedListWithoutTheRequestedChapterIsFetchedAgain() = runTest {
        chapters = listOf(First, Second)
        repository.orderedChapters(NOVEL_ID)
        chapters = listOf(First, Second, Third)

        val reader = readerViewModel(Third.id)

        assertEquals(listOf(NOVEL_ID, NOVEL_ID), listRequests)
        assertEquals(Second, reader.uiState.value.previousChapter)
    }

    @Test
    fun openNextKeepsTheCurrentChapterWhileTheNeighbourLoads() = runTest {
        val reader = readerViewModel(First.id)
        chapterGate = CompletableDeferred()

        reader.onAction(ReaderAction.OpenNext)

        val loading = reader.uiState.value
        assertTrue(loading.loadingAdjacent)
        assertFalse(loading.isLoading)
        assertEquals(First.id, loading.chapter?.id)
        chapterGate?.complete(Unit)
        assertFalse(reader.uiState.value.loadingAdjacent)
        assertEquals(Second.id, reader.uiState.value.chapter?.id)
    }

    @Test
    fun theNextChapterFetchedOnceTheCurrentOneShowsOpensWithoutAnotherRequest() = runTest {
        val reader = readerViewModel(First.id)

        reader.onAction(ReaderAction.ChapterShown(First.id))
        assertEquals(listOf(First.id, Second.id), chapterRequests)
        chapterGate = CompletableDeferred()
        reader.onAction(ReaderAction.OpenNext)

        assertEquals(Second.id, reader.uiState.value.chapter?.id)
        assertFalse(reader.uiState.value.loadingAdjacent)
        assertEquals(listOf(First.id, Second.id), chapterRequests)
    }

    @Test
    fun aRetryAfterAnOfflineOpeningFetchesTheSavedProgressAgain() = runTest {
        offline = true
        progress = listOf(chapterProgress(chapterId = Second.id, scrollPosition = SAVED_PERCENT))

        val reader = readerViewModel(Second.id)
        offline = false

        reader.onAction(ReaderAction.Retry)

        assertEquals(Second.id, reader.uiState.value.chapter?.id)
        assertEquals(SAVED_PERCENT, reader.uiState.value.initialPercent)
    }

    private fun readerViewModel(chapterId: Long) = ReaderViewModel(
        savedStateHandle = SavedStateHandle(mapOf("novelId" to NOVEL_ID, "chapterId" to chapterId)),
        chapterRepository = repository,
        progressRepository = ProgressRepository(progressApi),
        favoriteRepository = FavoriteRepository(FakeChapterFavoriteApi()),
        preferencesStore = PreferencesStore(
            storage = InMemorySharedPreferences(),
            scope = CoroutineScope(mainDispatcherRule.dispatcher),
            pushToServer = { ApiResult.Success(Unit) },
        ),
        chapterActivity = ChapterActivityRepository(
            notificationRepository(FakeNotificationApi()),
            PassageRepository(FakePassageActivityApi(), FakePassageCommentApi()),
        ),
    )
}
