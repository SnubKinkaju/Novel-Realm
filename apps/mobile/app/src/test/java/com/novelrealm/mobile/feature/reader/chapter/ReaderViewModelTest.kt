package com.novelrealm.mobile.feature.reader.chapter

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val NOVEL_ID = 3L
private const val UNKNOWN_CHAPTER_ID = 99L
private const val SAVED_PERCENT = 40
private const val END_PERCENT = 98
private const val LARGE_FONT_SIZE = 24
private const val OFFLINE_MESSAGE = "Impossible de joindre le serveur. Vérifie ta connexion."

private val First = chapterResponse(id = 11L, novelId = NOVEL_ID, chapterNumber = 1)
private val Second = chapterResponse(id = 12L, novelId = NOVEL_ID, chapterNumber = 2)
private val Third = chapterResponse(id = 13L, novelId = NOVEL_ID, chapterNumber = 3)

class ReaderViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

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
    private val markedRead = mutableListOf<Long>()
    private val savedPositions = mutableListOf<Pair<Long, Int>>()

    private val progressApi = FakeChapterProgressApi().apply {
        onNovelProgress = { progress }
        onSetRead = { chapterId, body ->
            markedRead += chapterId
            chapterProgress(chapterId = chapterId, read = body.read)
        }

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
    fun openNextLoadsTheFollowingChapterThroughALoadingState() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.uiState.test {
            assertEquals(First.id, awaitItem().chapter?.id)

            viewModel.onAction(ReaderAction.OpenNext)
            assertTrue(awaitItem().isLoading)

            val loaded = awaitItem()
            assertEquals(Second.id, loaded.chapter?.id)
            assertEquals(First, loaded.previousChapter)
            assertEquals(Third, loaded.nextChapter)
        }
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
        assertEquals(listOf(First.id to END_PERCENT), savedPositions)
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
    fun aChangeOfTheReadingPreferencesReachesTheSharedStore() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.onAction(ReaderAction.UpdatePreferences { it.copy(fontSize = LARGE_FONT_SIZE) })

        assertEquals(LARGE_FONT_SIZE, preferencesStore.state.value.reader.fontSize)
        assertEquals(LARGE_FONT_SIZE, viewModel.uiState.value.preferences.fontSize)
    }

    private fun readerViewModel(chapterId: Long) = ReaderViewModel(
        savedStateHandle = SavedStateHandle(mapOf("novelId" to NOVEL_ID, "chapterId" to chapterId)),
        chapterRepository = ChapterRepository(chapterApi),
        progressRepository = ProgressRepository(progressApi),
        favoriteRepository = FavoriteRepository(favoriteApi),
        preferencesStore = preferencesStore,
    )
}
