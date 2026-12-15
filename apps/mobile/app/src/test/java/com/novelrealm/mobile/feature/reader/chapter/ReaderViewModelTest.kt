package com.novelrealm.mobile.feature.reader.chapter

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository as NovelMarks
import com.novelrealm.mobile.core.designsystem.text.UiText
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.client.model.NotificationReadResponse
import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.anchor.FakeAnnotationAnchorApi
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
import com.novelrealm.mobile.core.data.reading.chapterFavorite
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

private const val NOVEL_ID = 3L
private const val UNKNOWN_CHAPTER_ID = 99L
private const val SAVED_PERCENT = 40
private const val END_PERCENT = 100
private const val LARGE_FONT_SIZE = 24
private val OFFLINE_MESSAGE = UiText.Resource(R.string.error_network_unreachable_message)

private val First = chapterResponse(id = 11L, novelId = NOVEL_ID, chapterNumber = 1)
private val Second = chapterResponse(id = 12L, novelId = NOVEL_ID, chapterNumber = 2)
private val Third = chapterResponse(id = 13L, novelId = NOVEL_ID, chapterNumber = 3)

class ReaderViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val notificationApi = FakeNotificationApi()

    @Test
    fun displayingANewChapterAcknowledgesItsAnnouncementOnceIndependentlyOfProgress() = runTest {
        val seen = mutableListOf<Long>()
        notificationApi.onMarkChapterRead = { id ->
            seen += id
            NotificationReadResponse(1, 0)
        }

        val viewModel = readerViewModel(First.id)
        assertEquals(0, seen.size)
        viewModel.onAction(ReaderAction.ChapterShown(First.id))
        viewModel.onAction(ReaderAction.ChapterShown(First.id))

        assertEquals(listOf(First.id), seen)
        assertEquals(listOf(First.id), openings)
        assertTrue(markedRead.isEmpty())
    }

    private val chapters = listOf(Third, First, Second)
    private var listFails = false

    private val chapterApi = FakeChapterApi().apply {
        onFindAllByNovel = {
            if (listFails) throw IOException("offline")
            chapters
        }

        onFindById = { id ->
            val chapter = chapters.firstOrNull { it.id == id } ?: throw IOException("offline")
            chapterDetailResponse(chapter, content = "Chapitre ${chapter.chapterNumber}")
        }
    }

    private var progress = emptyList<ChapterProgressResponse>()
    private val openings = mutableListOf<Long>()
    private val markedRead = mutableListOf<Long>()
    private val savedPositions = mutableListOf<Pair<Long, Int>>()

    private val progressApi = FakeChapterProgressApi().apply {
        onNovelProgress = { progress }
        onFinish = { markedRead += it }
        onOpen = { openings += it }

        onSavePosition = { chapterId, body ->
            savedPositions += chapterId to body.percent
            chapterProgress(chapterId = chapterId, scrollPosition = body.percent)
        }
    }

    private val preferencesStore = PreferencesStore(
        storage = InMemorySharedPreferences(),
        scope = CoroutineScope(mainDispatcherRule.dispatcher),
        pushToServer = { ApiResult.Success(Unit) },
    )

    private var favorites = emptyList<Long>()
    private val added = mutableListOf<Long>()
    private val removed = mutableListOf<Long>()

    private val favoriteApi = FakeChapterFavoriteApi().apply {
        onListForNovel = { favorites.map { chapterId -> chapterFavorite(chapterId = chapterId, novelId = NOVEL_ID) } }
        onAdd = { chapterId ->
            added += chapterId
            chapterFavorite(chapterId = chapterId, novelId = NOVEL_ID)
        }

        onRemove = { chapterId -> removed += chapterId }
    }

    @Test
    fun openingShowsTheChapterWithItsNeighboursBookmarkAndResumePosition() = runTest {
        progress = listOf(chapterProgress(chapterId = Second.id, scrollPosition = SAVED_PERCENT))
        favorites = listOf(Second.id)

        val state = readerViewModel(Second.id).uiState.value

        assertFalse(state.isLoading)
        assertEquals(Second.id, state.chapter?.id)
        assertEquals(listOf(First, Second, Third), state.chapters)
        assertEquals(First, state.previousChapter)
        assertEquals(Third, state.nextChapter)
        assertEquals(2, state.position)
        assertEquals(SAVED_PERCENT, state.initialPercent)
        assertTrue(state.isFavorite)
        assertFalse(state.isRead)
    }

    @Test
    fun aChapterAlreadyReadReopensAtItsTop() = runTest {
        progress = listOf(
            chapterProgress(chapterId = Second.id, read = true, scrollPosition = SAVED_PERCENT),
        )

        val state = readerViewModel(Second.id).uiState.value

        assertEquals(0, state.initialPercent)
        assertTrue(state.isRead)
    }

    @Test
    fun withoutTheChapterListTheChapterOpensWithoutNeighbours() = runTest {
        listFails = true

        val state = readerViewModel(Second.id).uiState.value

        assertEquals(Second.id, state.chapter?.id)
        assertNull(state.previousChapter)
        assertNull(state.nextChapter)
        assertEquals(0, state.position)
    }

    @Test
    fun aChapterThatFailsToLoadShowsWhyInsteadOfLoading() = runTest {
        val state = readerViewModel(UNKNOWN_CHAPTER_ID).uiState.value

        assertFalse(state.isLoading)
        assertNull(state.chapter)
        assertEquals(OFFLINE_MESSAGE, state.error)
    }

    @Test
    fun openNextLoadsTheFollowingChapterBehindTheCurrentOne() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.uiState.test {
            assertEquals(First.id, awaitItem().chapter?.id)

            viewModel.onAction(ReaderAction.OpenNext)

            val loading = awaitItem()
            assertTrue(loading.loadingAdjacent)
            assertFalse(loading.isLoading)
            assertEquals(First.id, loading.chapter?.id)

            val loaded = awaitItem()
            assertEquals(Second.id, loaded.chapter?.id)
            assertEquals(First, loaded.previousChapter)
            assertEquals(Third, loaded.nextChapter)
        }
    }

    @Test
    fun retryLoadsTheFailedNeighbourAndKeepsTheOriginalChapterUnread() = runTest {
        val viewModel = readerViewModel(First.id)
        chapterApi.onFindById = { throw IOException() }
        viewModel.onAction(ReaderAction.OpenNext)

        assertEquals(OFFLINE_MESSAGE, viewModel.uiState.value.error)
        chapterApi.onFindById = { chapterDetailResponse(chapters.first { chapter -> chapter.id == it }) }
        viewModel.onAction(ReaderAction.Retry)

        assertEquals(Second.id, viewModel.uiState.value.chapter?.id)
        assertTrue(markedRead.isEmpty())
    }

    @Test
    fun openPreviousOnTheFirstChapterChangesNothing() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.uiState.test {
            assertEquals(First.id, awaitItem().chapter?.id)

            viewModel.onAction(ReaderAction.OpenPrevious)
            expectNoEvents()
        }
    }

    @Test
    fun reachingTheEndMarksTheChapterReadOnlyOnce() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.onAction(ReaderAction.ScrollPercent(END_PERCENT))
        viewModel.onAction(ReaderAction.ScrollPercent(END_PERCENT))

        assertTrue(viewModel.uiState.value.isRead)
        assertEquals(listOf(First.id), markedRead)
        assertTrue(savedPositions.isEmpty())
    }

    @Test
    fun leavingARereadSavesItsPartialPositionUntilThisVisitFinishes() = runTest {
        progress = listOf(chapterProgress(chapterId = First.id, read = false, scrollPosition = END_PERCENT))

        val viewModel = readerViewModel(First.id)

        viewModel.onAction(ReaderAction.ChapterShown(First.id))
        viewModel.onAction(ReaderAction.ScrollPercent(SAVED_PERCENT, First.id, leaving = true))
        viewModel.onAction(ReaderAction.Finish)
        viewModel.onAction(ReaderAction.OpenNext)
        viewModel.onAction(ReaderAction.ScrollPercent(SAVED_PERCENT, First.id, leaving = true))

        assertEquals(listOf(First.id to SAVED_PERCENT), savedPositions)
        assertEquals(listOf(First.id), markedRead)
        assertEquals(listOf(First.id), openings)
    }

    @Test
    fun theResumePositionIsSavedOnlyOnceTheReaderMovedEnough() = runTest {
        val viewModel = readerViewModel(First.id)

        listOf(10, 11, 12, 13).forEach { percent -> viewModel.onAction(ReaderAction.ScrollPercent(percent)) }

        assertEquals(listOf(First.id to 10, First.id to 13), savedPositions)
        assertTrue(markedRead.isEmpty())
    }

    @Test
    fun toggleFavoriteBookmarksTheChapterThenRemovesTheBookmark() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.onAction(ReaderAction.ToggleFavorite)
        assertTrue(viewModel.uiState.value.isFavorite)
        assertEquals(listOf(First.id), added)

        viewModel.onAction(ReaderAction.ToggleFavorite)
        assertFalse(viewModel.uiState.value.isFavorite)
        assertEquals(listOf(First.id), removed)
    }

    @Test
    fun bookmarksRemainIndependentAndToggleSilentlyAfterChangingChapters() = runTest {
        val reader = readerViewModel(First.id)
        reader.onAction(ReaderAction.ToggleFavorite)
        reader.onAction(ReaderAction.OpenNext)
        reader.onAction(ReaderAction.ToggleFavorite)
        assertTrue(reader.uiState.value.notices.isEmpty())
        assertEquals(listOf(First.id, Second.id), added)

        reader.onAction(ReaderAction.OpenPrevious)
        assertTrue(reader.uiState.value.isFavorite)
        reader.onAction(ReaderAction.ToggleFavorite)
        assertEquals(listOf(First.id), removed)
        reader.onAction(ReaderAction.OpenNext)
        assertTrue(reader.uiState.value.isFavorite)
    }

    @Test
    fun aFailedBookmarkRestoresItsIconAndExplainsTheFailure() = runTest {
        favoriteApi.onAdd = { throw IOException() }

        val reader = readerViewModel(First.id)
        reader.onAction(ReaderAction.ToggleFavorite)

        assertFalse(reader.uiState.value.isFavorite)
        assertEquals(OFFLINE_MESSAGE, reader.uiState.value.notices.single().message)
        reader.onAction(ReaderAction.DismissNotice(reader.uiState.value.notices.single().id))
        assertTrue(reader.uiState.value.notices.isEmpty())
    }

    @Test
    fun aSecondBookmarkTapTakesEffectWhileTheFirstWriteIsPending() = runTest {
        val response = CompletableDeferred<Unit>()
        favoriteApi.onAdd = { chapter ->
            added += chapter
            response.await()
            chapterFavorite(chapterId = chapter, novelId = NOVEL_ID)
        }

        val reader = readerViewModel(First.id)
        reader.onAction(ReaderAction.ToggleFavorite)
        assertTrue(reader.uiState.value.isFavorite)
        reader.onAction(ReaderAction.ToggleFavorite)

        assertFalse(reader.uiState.value.isFavorite)
        response.complete(Unit)
        assertEquals(listOf(First.id), added)
        assertEquals(listOf(First.id), removed)
        assertTrue(reader.uiState.value.notices.isEmpty())
    }

    @Test
    fun aFailedFinishRestoresThePositionAndCanBeRetried() = runTest {
        progress = listOf(chapterProgress(chapterId = First.id, scrollPosition = SAVED_PERCENT))
        progressApi.onFinish = { throw IOException() }

        val reader = readerViewModel(First.id)
        reader.onAction(ReaderAction.Finish)

        assertFalse(reader.uiState.value.isRead)
        assertEquals(OFFLINE_MESSAGE, reader.uiState.value.notices.single().message)
        reader.onAction(ReaderAction.OpenNext)
        reader.onAction(ReaderAction.OpenPrevious)
        assertEquals(SAVED_PERCENT, reader.uiState.value.initialPercent)

        progressApi.onFinish = { markedRead += it }
        reader.onAction(ReaderAction.Finish)
        assertTrue(reader.uiState.value.isRead)
        assertEquals(listOf(First.id), markedRead)
    }

    @Test
    fun finishingExplicitlyUpdatesTheChapterWithoutInterruptingReading() = runTest {
        progress = listOf(chapterProgress(chapterId = First.id, scrollPosition = SAVED_PERCENT))

        val reader = readerViewModel(First.id)
        reader.onAction(ReaderAction.Finish)
        assertTrue(reader.uiState.value.isRead)
        assertTrue(reader.uiState.value.notices.isEmpty())

        reader.onAction(ReaderAction.OpenNext)
        assertFalse(reader.uiState.value.isRead)
        reader.onAction(ReaderAction.OpenPrevious)
        assertTrue(reader.uiState.value.isRead)
        assertEquals(listOf(First.id), markedRead)
    }

    @Test
    fun aChangeOfTheReadingPreferencesReachesTheSharedStore() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.onAction(ReaderAction.UpdatePreferences { it.copy(fontSize = LARGE_FONT_SIZE) })

        assertEquals(LARGE_FONT_SIZE, preferencesStore.state.value.reader.fontSize)
        assertEquals(LARGE_FONT_SIZE, viewModel.uiState.value.preferences.fontSize)
    }

    private fun readerViewModel(chapterId: Long) = ReaderViewModel(
        savedStateHandle = SavedStateHandle(mapOf("novelId" to NOVEL_ID, "chapterId" to chapterId)),
        chapterRepository = ChapterRepository(chapterApi),
        marks = NovelMarks(ProgressRepository(progressApi), FavoriteRepository(favoriteApi)),
        preferencesStore = preferencesStore,
        chapterActivity = ChapterActivityRepository(
            notificationRepository(notificationApi),
            PassageRepository(FakePassageActivityApi(), FakePassageCommentApi()),
            AnchorRepository(FakeAnnotationAnchorApi(), mainDispatcherRule.dispatcher),
        ),
    )
}
