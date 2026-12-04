package com.novelrealm.mobile.feature.novel.detail

import app.cash.turbine.test
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.FakeGenreApi
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentApi
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentFeedbackApi
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.reading.chapterProgress
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val NOVEL_ID = 1L

private val Novel = novelDetailResponse(id = NOVEL_ID, title = "Dune")
private val Chapter1 = chapterResponse(id = 10L, novelId = NOVEL_ID, chapterNumber = 1)
private val Chapter2 = chapterResponse(id = 20L, novelId = NOVEL_ID, chapterNumber = 2)
private val Chapter3 = chapterResponse(id = 30L, novelId = NOVEL_ID, chapterNumber = 3)

class NovelDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val backend = NovelBackendFake()

    @Test
    fun loadShowsTheNovelWithItsChaptersInReadingOrderOnceEverySourceAnswered() = runTest {
        val novelAnswer = CompletableDeferred<NovelDetailResponse>()
        backend.novelAnswer = novelAnswer

        val viewModel = backend.viewModel()

        viewModel.uiState.test {
            val loading = awaitItem()
            assertTrue(loading.isLoading)
            assertNull(loading.novel)

            novelAnswer.complete(Novel)

            val loaded = awaitItem()
            assertFalse(loaded.isLoading)
            assertEquals(Novel, loaded.novel)
            assertEquals(listOf(Chapter1, Chapter2, Chapter3), loaded.chapters)
            assertEquals(Chapter2, loaded.resumeChapter)
            assertEquals(mapOf(Chapter3.id to 4L), loaded.commentCounts)
        }
    }

    @Test
    fun aFailedNovelShowsItsErrorAndRetryLoadsAgain() = runTest {
        backend.novelFailure = IOException("offline")

        val viewModel = backend.viewModel()

        assertEquals(ApiResult.Error(code = null, message = "").userMessage(), viewModel.uiState.value.error)

        backend.novelFailure = null
        viewModel.onAction(NovelDetailAction.Retry)

        assertNull(viewModel.uiState.value.error)
        assertEquals(Novel, viewModel.uiState.value.novel)
    }

    @Test
    fun theShowingDuringTheLoadRefreshesNothingAndALaterOneReloadsTheProgress() = runTest {
        val novelAnswer = CompletableDeferred<NovelDetailResponse>()
        backend.novelAnswer = novelAnswer

        val viewModel = backend.viewModel()
        val callsOfTheLoad = backend.progressCalls

        viewModel.onAction(NovelDetailAction.RefreshProgress)
        assertEquals(callsOfTheLoad, backend.progressCalls)

        novelAnswer.complete(Novel)
        viewModel.onAction(NovelDetailAction.RefreshProgress)
        assertEquals(callsOfTheLoad + 1, backend.progressCalls)
    }

    @Test
    fun aRangeIsSelectedInReadingOrderWhateverTheSortShown() = runTest {
        val viewModel = backend.viewModel()

        viewModel.onAction(NovelDetailAction.ToggleSortOrder)
        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Toggle(Chapter3.id)))
        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.ExtendTo(Chapter1.id)))

        val uiState = viewModel.uiState.value
        assertEquals(listOf(Chapter3, Chapter2, Chapter1), uiState.orderedChapters)
        assertEquals(setOf(Chapter1.id, Chapter2.id, Chapter3.id), uiState.selection.selectedIds)
    }
}

/** The server of the page: the calls the page makes answer. */
private class NovelBackendFake {

    var novelAnswer = CompletableDeferred(Novel)
    var novelFailure: Exception? = null

    var progressCalls = 0
        private set

    private val novelApi = FakeNovelApi().apply {
        onFindById = { novelFailure?.let { failure -> throw failure } ?: novelAnswer.await() }
    }

    private val chapterApi = FakeChapterApi().apply {
        onFindAllByNovel = { listOf(Chapter3, Chapter1, Chapter2) }
    }

    private val progressApi = FakeChapterProgressApi().apply {
        onNovelProgress = {
            progressCalls += 1
            listOf(chapterProgress(chapterId = Chapter1.id, read = true))
        }
    }

    private val commentApi = FakeChapterCommentApi().apply {
        onCountsByNovel = { mapOf(Chapter3.id.toString() to 4L) }
    }

    fun viewModel() = NovelDetailViewModel(
        novelId = NOVEL_ID,
        novelRepository = NovelRepository(novelApi, FakeGenreApi()),
        chapterRepository = ChapterRepository(chapterApi),
        progressRepository = ProgressRepository(progressApi),
        favoriteRepository = FavoriteRepository(FakeChapterFavoriteApi()),
        commentRepository = CommentRepository(commentApi, FakeChapterCommentFeedbackApi()),
    )
}
