package com.novelrealm.mobile.ui.detail.novel

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.catalog.FakeCategoryApi
import com.novelrealm.mobile.data.remote.api.catalog.FakeChapterApi
import com.novelrealm.mobile.data.remote.api.catalog.FakeNovelApi
import com.novelrealm.mobile.data.remote.api.discussion.FakeCommentApi
import com.novelrealm.mobile.data.remote.api.library.FakeFavoriteApi
import com.novelrealm.mobile.data.remote.api.library.FakeLibraryApi
import com.novelrealm.mobile.data.remote.api.library.FakeProgressApi
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import com.novelrealm.mobile.data.remote.dto.library.LibraryEntryDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.catalog.CategoryRepository
import com.novelrealm.mobile.data.repository.catalog.ChapterRepository
import com.novelrealm.mobile.data.repository.catalog.NovelRepository
import com.novelrealm.mobile.data.repository.discussion.CommentRepository
import com.novelrealm.mobile.data.repository.library.FavoriteRepository
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import com.novelrealm.mobile.data.repository.library.ProgressRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.ui.detail.selection.ChapterSelectionChange
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 1L
private const val STATUS = "READING"

private val Novel = NovelDetailDto(id = NOVEL_ID, title = "Dune")
private val Chapter1 = ChapterDto(id = 10L, novelId = NOVEL_ID, chapterNumber = 1)
private val Chapter2 = ChapterDto(id = 20L, novelId = NOVEL_ID, chapterNumber = 2)
private val Chapter3 = ChapterDto(id = 30L, novelId = NOVEL_ID, chapterNumber = 3)

class NovelDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val backend = NovelBackendFake()

    @Test
    fun loadShowsTheNovelWithItsChaptersInReadingOrderOnceEverySourceAnswered() = runTest {
        val novelAnswer = CompletableDeferred<NovelDetailDto>()
        backend.novelAnswer = novelAnswer
        val viewModel = backend.viewModel()

        viewModel.state.test {
            val loading = awaitItem()
            assertTrue(loading.isLoading)
            assertNull(loading.novel)

            novelAnswer.complete(Novel)
            val loaded = awaitItem()
            assertFalse(loaded.isLoading)
            assertEquals(Novel, loaded.novel)
            assertEquals(listOf(Chapter1, Chapter2, Chapter3), loaded.chapters)
            assertEquals(STATUS, loaded.libraryStatus)
            assertEquals(Chapter2, loaded.resumeChapter)
            assertEquals(mapOf(Chapter3.id to 4L), loaded.commentCounts)
        }
    }

    @Test
    fun aFailedNovelShowsItsErrorAndRetryLoadsAgain() = runTest {
        backend.novelFailure = IOException("offline")
        val viewModel = backend.viewModel()

        assertEquals(ApiResult.Error(code = null, message = "").userMessage(), viewModel.state.value.error)

        backend.novelFailure = null
        viewModel.load()

        assertNull(viewModel.state.value.error)
        assertEquals(Novel, viewModel.state.value.novel)
    }

    @Test
    fun theFirstCompositionRefreshesNothingAndALaterOneReloadsTheProgress() = runTest {
        val viewModel = backend.viewModel()
        val callsAfterLoad = backend.progressCalls

        viewModel.refreshOnReturn()
        assertEquals(callsAfterLoad, backend.progressCalls)

        viewModel.refreshOnReturn()
        assertEquals(callsAfterLoad + 1, backend.progressCalls)
    }

    @Test
    fun aRangeIsSelectedInReadingOrderWhateverTheSortShown() = runTest {
        val viewModel = backend.viewModel()

        viewModel.toggleSortOrder()
        viewModel.changeSelection(ChapterSelectionChange.Toggle(Chapter3.id))
        viewModel.changeSelection(ChapterSelectionChange.ExtendTo(Chapter1.id))

        val state = viewModel.state.value
        assertEquals(listOf(Chapter3, Chapter2, Chapter1), state.orderedChapters)
        assertEquals(setOf(Chapter1.id, Chapter2.id, Chapter3.id), state.selection.selectedIds)
    }
}

/** The server of the page: the calls the page makes answer. */
private class NovelBackendFake {

    var novelAnswer = CompletableDeferred(Novel)
    var novelFailure: Exception? = null

    var progressCalls = 0
        private set

    private val novelApi = FakeNovelApi().apply {
        onGetNovel = { novelFailure?.let { failure -> throw failure } ?: novelAnswer.await() }
    }

    private val chapterApi = FakeChapterApi().apply {
        onGetChaptersByNovel = { listOf(Chapter3, Chapter1, Chapter2) }
    }

    private val progressApi = FakeProgressApi().apply {
        onGetNovelProgress = {
            progressCalls += 1
            listOf(ChapterProgressDto(chapterId = Chapter1.id, read = true))
        }
    }

    private val libraryApi = FakeLibraryApi().apply {
        onGetLibrary = {
            listOf(LibraryEntryDto(novel = NovelDto(id = NOVEL_ID, title = Novel.title), status = STATUS))
        }
    }

    private val commentApi = FakeCommentApi().apply {
        onGetCountsByNovel = { mapOf(Chapter3.id.toString() to 4L) }
    }

    fun viewModel() = NovelDetailViewModel(
        novelId = NOVEL_ID,
        repositories = NovelDetailRepositories(
            novel = NovelRepository(novelApi),
            chapter = ChapterRepository(chapterApi),
            reading = ReadingRepositories(
                progress = ProgressRepository(progressApi),
                favorite = FavoriteRepository(FakeFavoriteApi()),
                comment = CommentRepository(commentApi),
            ),
            library = LibraryRepositories(LibraryRepository(libraryApi), CategoryRepository(FakeCategoryApi())),
        ),
    )
}
