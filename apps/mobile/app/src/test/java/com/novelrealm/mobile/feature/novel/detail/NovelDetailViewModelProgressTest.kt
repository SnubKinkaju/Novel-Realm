package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.core.data.reading.ChapterGestureStore
import com.novelrealm.client.model.ChapterMarksRequest
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.FakeGenreApi
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FakeNovelReadingApi
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.reading.chapterFavorite
import com.novelrealm.mobile.core.data.reading.chapterProgress
import com.novelrealm.mobile.feature.novel.filter.ChapterListFilter
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 1L

private val Novel = novelDetailResponse(id = NOVEL_ID, title = "Dune")

private val Chapters = (1..4).map { number ->
    chapterResponse(id = number * 10L, novelId = NOVEL_ID, chapterNumber = number)
}

/** Marking the chapters read or unread and bookmarking them, once the page has loaded. */
class NovelDetailViewModelProgressTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var storedProgress: List<ChapterProgressResponse> = emptyList()
    private var progressRefused = false
    private val batches = mutableListOf<ChapterMarksRequest>()

    private var knownChapterIds: Set<Long> = Chapters.map { it.id }.toSet()

    private val progressApi = FakeChapterProgressApi().apply {
        onNovelProgress = { storedProgress }

    }

    private var bookmarkRefused = false
    private var refusedBookmarkIds: Set<Long> = emptySet()
    private val bookmarked = mutableListOf<Long>()

    private val favoriteApi = FakeChapterFavoriteApi().apply {
        onListForNovel = { novelId -> bookmarked.map { chapterFavorite(chapterId = it, novelId = novelId) } }
    }

    private val novelReading = FakeNovelReadingApi().apply {
        onRead = { request ->
            refuseIfAsked()
            batches += request

            val accepted = (request.enabledIds + request.disabledIds).filter { it in knownChapterIds }
            val prior = storedProgress.associateBy { it.chapterId }
            storedProgress = (prior + accepted.associateWith { id ->
                (prior[id] ?: chapterProgress(id)).copy(read = id in request.enabledIds)
            }).values.toList()

            accepted
        }

        onBookmarks = { request ->
            val ids = request.enabledIds + request.disabledIds

            if (bookmarkRefused || ids.any { it in refusedBookmarkIds }) throw IOException("offline")
            bookmarked += request.enabledIds
            bookmarked.removeAll(request.disabledIds.toSet())
            ids
        }
    }

    private val viewModel by lazy {
        NovelDetailViewModel(
            novelId = NOVEL_ID,
            novelRepository = NovelRepository(FakeNovelApi().apply { onFindById = { Novel } }, FakeGenreApi()),
            readingRepository = NovelReadingRepository(novelReading),
            chapterRepository = ChapterRepository(FakeChapterApi().apply {
                onFindAllByNovel = { Chapters }
                onFindById = { id -> chapterDetailResponse(Chapters.first { it.id == id }) }
            }),
            gestureStore = ChapterGestureStore(InMemorySharedPreferences()),
            activityRepository = ChapterActivityRepository(
                progressRepository = ProgressRepository(progressApi),
                favoriteRepository = FavoriteRepository(favoriteApi),
            ),
        )
    }

    @Test
    fun reversingEachSwipeUpdatesOnlyItsOwnState() = runTest {
        val state = viewModel.uiState
        viewModel.onAction(NovelDetailAction.MarkChapterRead(10L, true))
        viewModel.onAction(NovelDetailAction.ToggleBookmark(10L))
        viewModel.onAction(NovelDetailAction.MarkChapterRead(10L, false))

        assertFalse(state.value.isRead(10L))
        assertTrue(10L in state.value.favoriteChapterIds)
        viewModel.onAction(NovelDetailAction.ToggleBookmark(10L))
        assertTrue(state.value.favoriteChapterIds.isEmpty())
        assertNull(state.value.listError)
    }

    @Test
    fun markingPreviousSendsEarlierChaptersInOneBatch() = runTest {
        select(40L)
        viewModel.onAction(NovelDetailAction.MarkPreviousAsRead)

        assertEquals(listOf(ChapterMarksRequest(enabledIds = listOf(10L, 20L, 30L), disabledIds = emptyList())),
            batches)
        assertEquals(setOf(10L, 20L, 30L), viewModel.uiState.value.progress.filterValues { it.read }.keys)
    }

    @Test
    fun aRefusedBatchPutsBackTheProgressHeldBefore() = runTest {
        progressRefused = true
        storedProgress = listOf(chapterProgress(chapterId = 40L, read = true))

        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.SelectAll))
        viewModel.onAction(NovelDetailAction.MarkSelectedRead(read = true))

        assertEquals(mapOf(40L to ChapterProgress(chapterId = 40L, read = true)), viewModel.uiState.value.progress)
    }

    @Test
    fun aRefusedSingleTogglePutsBackTheProgressHeldBefore() = runTest {
        progressRefused = true
        storedProgress = listOf(chapterProgress(chapterId = 40L, read = true))

        viewModel.onAction(NovelDetailAction.MarkChapterRead(chapterId = 20L, read = true))

        assertEquals(mapOf(40L to ChapterProgress(chapterId = 40L, read = true)), viewModel.uiState.value.progress)
    }

    @Test
    fun markingPreviousStopsBeforeTheSelectedNumber() = runTest {
        select(30L)

        viewModel.onAction(NovelDetailAction.MarkPreviousAsRead)

        assertEquals(listOf(10L, 20L), batches.single().enabledIds)
    }

    @Test
    fun aBookmarkShowsAtOnceAndARefusalPutsItBack() = runTest {
        viewModel.onAction(NovelDetailAction.ToggleBookmark(chapterId = 20L))
        assertEquals(setOf(20L), viewModel.uiState.value.favoriteChapterIds)

        bookmarkRefused = true
        viewModel.onAction(NovelDetailAction.ToggleBookmark(chapterId = 30L))

        assertEquals(setOf(20L), viewModel.uiState.value.favoriteChapterIds)
    }

    @Test
    fun theOppositeSelectionCommandRemovesTheBookmarks() = runTest {
        select(10L, 40L)

        viewModel.onAction(NovelDetailAction.BookmarkSelected(bookmarked = true))

        assertEquals(listOf(10L, 40L), bookmarked)
        assertEquals(setOf(10L, 40L), viewModel.uiState.value.favoriteChapterIds)
        select(10L, 40L)
        viewModel.onAction(NovelDetailAction.BookmarkSelected(bookmarked = false))
        assertEquals(emptyList<Long>(), bookmarked)
        assertNull(viewModel.uiState.value.listError)
    }

    @Test
    fun markingPreviousSendsOnlyTheChaptersNotYetRead() = runTest {
        storedProgress = listOf(chapterProgress(chapterId = 20L, read = true))

        select(40L)
        viewModel.onAction(NovelDetailAction.MarkPreviousAsRead)

        assertEquals(listOf(10L, 30L), batches.single().enabledIds)
        assertNull(viewModel.uiState.value.listError)
    }

    @Test
    fun markingPreviousReachesTheChaptersTheFilterHides() = runTest {
        viewModel.onAction(NovelDetailAction.ChangeFilter(ChapterListFilter(query = "4")))

        select(40L)
        viewModel.onAction(NovelDetailAction.MarkPreviousAsRead)

        assertEquals(listOf(10L, 20L, 30L), batches.single().enabledIds)
    }

    @Test
    fun markingAChapterUnreadKeepsItsSavedPosition() = runTest {
        storedProgress = listOf(chapterProgress(chapterId = 20L, read = true, scrollPosition = 42))

        viewModel.onAction(NovelDetailAction.MarkChapterRead(chapterId = 20L, read = false))

        assertEquals(ChapterProgress(chapterId = 20L, read = false, scrollPosition = 42), progressOf(20L))
    }

    @Test
    fun aRefusedRowMarkPutsTheRowBackAndNamesTheChapter() = runTest {
        progressRefused = true

        viewModel.onAction(NovelDetailAction.MarkChapterRead(chapterId = 20L, read = true))

        assertNull(progressOf(20L))
        assertEquals(UiText.Plural(R.plurals.novel_mark_read_failed_message, 1, listOf(2)),
            viewModel.uiState.value.listError)
    }

    @Test
    fun aSuccessfulBulkMarkClosesTheSelectionAndARefusedOneGivesItBack() = runTest {
        select(10L, 20L)
        viewModel.onAction(NovelDetailAction.MarkSelectedRead(read = true))
        assertFalse(viewModel.uiState.value.selection.isActive)

        progressRefused = true
        select(30L, 40L)
        viewModel.onAction(NovelDetailAction.MarkSelectedRead(read = true))

        assertEquals(setOf(30L, 40L), viewModel.uiState.value.selection.selectedIds)
        assertEquals(UiText.Plural(R.plurals.novel_mark_read_failed_message, 2), viewModel.uiState.value.listError)
    }

    @Test
    fun aPartialResponseReconcilesTheOptimisticMarksWithTheServer() = runTest {
        knownChapterIds = setOf(10L)
        select(30L)
        viewModel.onAction(NovelDetailAction.MarkPreviousAsRead)

        assertEquals(setOf(10L), viewModel.uiState.value.progress.filterValues { it.read }.keys)
        assertNull(viewModel.uiState.value.listError)
    }

    @Test
    fun markingChaptersAlreadyReadIsAQuietNoOp() = runTest {
        storedProgress = Chapters.map { chapterProgress(chapterId = it.id, read = true) }

        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.SelectAll))
        viewModel.onAction(NovelDetailAction.MarkSelectedRead(read = true))

        assertEquals(emptyList<ChapterMarksRequest>(), batches)
        assertNull(viewModel.uiState.value.listError)
    }

    @Test
    fun aRefusedBookmarkBatchRestoresTheWholeSelection() = runTest {
        refusedBookmarkIds = setOf(30L)
        select(10L, 30L)

        viewModel.onAction(NovelDetailAction.BookmarkSelected(bookmarked = true))

        assertEquals(emptySet<Long>(), viewModel.uiState.value.favoriteChapterIds)
        assertEquals(UiText.Plural(R.plurals.novel_bookmark_failed_message, 2), viewModel.uiState.value.listError)
    }

    private fun progressOf(chapterId: Long): ChapterProgress? = viewModel.uiState.value.progress[chapterId]

    private fun select(vararg chapterIds: Long) {
        chapterIds.forEach { id ->
            viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Toggle(id)))
        }
    }

    private fun refuseIfAsked() {
        if (progressRefused) throw IOException("offline")
    }
}
