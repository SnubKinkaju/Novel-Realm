package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.client.model.ChapterDirection
import com.novelrealm.mobile.feature.novel.filter.InheritedView
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.core.data.reading.ChapterGestureStore
import com.novelrealm.client.model.ChapterSort
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.FakeGenreApi
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FakeNovelReadingApi
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.reading.chapterFavorite
import com.novelrealm.mobile.core.data.reading.chapterProgress
import com.novelrealm.mobile.feature.novel.filter.ChapterListFilter
import com.novelrealm.mobile.feature.novel.filter.ReadFilter
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 1L

private val Novel = novelDetailResponse(id = NOVEL_ID, title = "Dune")

private val Chapters = (1..4).map { number ->
    val title = if (number == 3) "Arrakis" else ""
    chapterResponse(id = number * 10L, novelId = NOVEL_ID, chapterNumber = number, title = title)
}

class NovelDetailViewModelListTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var chaptersFailure: Exception? = null

    private val viewModel by lazy {
        NovelDetailViewModel(
            novelId = NOVEL_ID,
            novelRepository = NovelRepository(FakeNovelApi().apply { onFindById = { Novel } }, FakeGenreApi()),
            readingRepository = NovelReadingRepository(FakeNovelReadingApi()),
            chapterRepository = ChapterRepository(
                FakeChapterApi().apply {
                    onFindAllByNovel = { chaptersFailure?.let { failure -> throw failure } ?: Chapters }
                    onFindById = { id -> chapterDetailResponse(Chapters.first { it.id == id }) }
                },
            ),
            gestureStore = ChapterGestureStore(InMemorySharedPreferences()),
            activityRepository = ChapterActivityRepository(
                progressRepository = ProgressRepository(
                    FakeChapterProgressApi().apply {
                        onNovelProgress = {
                            listOf(
                                chapterProgress(chapterId = 10L, read = true),
                                chapterProgress(chapterId = 20L, scrollPosition = 42),
                            )
                        }
                    },
                ),
                favoriteRepository = FavoriteRepository(
                    FakeChapterFavoriteApi().apply {
                        onListForNovel = { novelId -> listOf(chapterFavorite(chapterId = 30L, novelId = novelId)) }
                    },
                ),
            ),
        )
    }

    @Test
    fun unclassifiedReviewsOnlyOpenAutomaticallyAfterTheServerConfirmsEveryChapterIsRead() {
        val page = NovelDetailUiState(NOVEL_ID)
        val partial = NovelResumeResponse(null, ResumeMode.RESUME, 1, null, 4)

        assertFalse(page.hasReadAllChapters)
        assertFalse(page.copy(resume = partial.copy(readChapters = 0, totalChapters = 0)).hasReadAllChapters)
        assertFalse(page.copy(resume = partial).hasReadAllChapters)
        assertTrue(page.copy(resume = partial.copy(readChapters = 4)).hasReadAllChapters)
    }

    @Test
    fun chapterLabelsPreserveFallbacksNumberOnlyAndFrenchCounts() {
        val page = NovelDetailUiState(NOVEL_ID)
        val row = page.rowOf(Chapters.first().copy(title = "La vigie"))

        assertEquals(UiText.Raw("La vigie"), row.listTitle)
        assertEquals(UiText.Resource(R.string.common_chapter_number, listOf(1)), row.copy(numberOnly = true).listTitle)
        assertEquals(UiText.Resource(R.string.common_chapter_number, listOf(1)),
            row.copy(chapter = row.chapter.copy(title = "  ")).listTitle)

        val summary = page.listSummary(0)
        assertEquals(UiText.Plural(R.plurals.ui_chapter_total_count, 0), summary.countLabel)
        assertEquals(UiText.Plural(R.plurals.ui_chapter_total_count, 1), summary.copy(total = 1).countLabel)
        assertEquals(UiText.Plural(R.plurals.ui_chapter_total_count, 2), summary.copy(total = 2).countLabel)
        assertEquals(UiText.Plural(R.plurals.ui_chapter_visible_count, 0, listOf(0, 2)),
            summary.copy(filtered = true, total = 2).countLabel)
        assertEquals(UiText.Plural(R.plurals.ui_chapter_visible_count, 2, listOf(2, 3)),
            summary.copy(filtered = true, shown = 2, total = 3).countLabel)
    }

    @Test
    fun eachReadFilterKeepsItsChapters() = runTest {
        assertEquals(listOf(20L, 30L, 40L), shownAfter(ChapterListFilter(read = ReadFilter.UNREAD)))
        assertEquals(listOf(20L), shownAfter(ChapterListFilter(read = ReadFilter.STARTED)))
        assertEquals(listOf(10L), shownAfter(ChapterListFilter(read = ReadFilter.READ)))
        assertEquals(listOf(30L), shownAfter(ChapterListFilter(bookmarkedOnly = true)))
    }

    @Test
    fun theSearchMatchesTheNumberOrTheTitleAndClosingItEmptiesIt() = runTest {
        assertEquals(listOf(30L), shownAfter(ChapterListFilter(query = "arra")))
        assertEquals(listOf(40L), shownAfter(ChapterListFilter(query = "4")))

        val page = viewModel.uiState.value
        assertEquals(UiText.Plural(R.plurals.ui_chapter_visible_count, 1, listOf(1, 4)),
            page.listSummary(page.shownChapters.size).countLabel)

        viewModel.onAction(NovelDetailAction.ShowSearch(open = true))
        viewModel.onAction(NovelDetailAction.ShowSearch(open = false))

        assertFalse(viewModel.uiState.value.searchOpen)
        assertEquals(ChapterListFilter(), viewModel.uiState.value.filter)
    }

    @Test
    fun selectingAllUnderAFilterTakesOnlyTheChaptersShown() = runTest {
        viewModel.onAction(NovelDetailAction.ChangeFilter(ChapterListFilter(read = ReadFilter.UNREAD)))

        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.SelectAll))

        assertEquals(setOf(20L, 30L, 40L), viewModel.uiState.value.selection.selectedIds)
    }

    @Test
    fun aFilterThatHidesASelectedChapterUnselectsIt() = runTest {
        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Toggle(10L)))
        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Toggle(20L)))

        viewModel.onAction(NovelDetailAction.ChangeFilter(ChapterListFilter(read = ReadFilter.UNREAD)))

        assertEquals(setOf(20L), viewModel.uiState.value.selection.selectedIds)
    }

    @Test
    fun aChapterListThatFailedIsToldApartFromANovelWithoutChapters() = runTest {
        chaptersFailure = IOException("offline")

        val uiState = viewModel.uiState.value

        assertTrue(uiState.chaptersFailed)
        assertTrue(uiState.listSummary(shownCount = 0).failed)
    }

    @Test
    fun aRefreshThatFailsKeepsThePageAndSaysSo() = runTest {
        val loaded = viewModel.uiState.value.chapters
        chaptersFailure = IOException("offline")

        viewModel.onAction(NovelDetailAction.Refresh)

        val uiState = viewModel.uiState.value
        assertEquals(loaded, uiState.chapters)
        assertFalse(uiState.isRefreshing)
        assertEquals(UiText.Resource(R.string.novel_refresh_failed_message), uiState.listError)
    }

    @Test
    fun aRefreshReadsTheChaptersAgain() = runTest {
        chaptersFailure = IOException("offline")
        assertTrue(viewModel.uiState.value.chaptersFailed)

        chaptersFailure = null
        viewModel.onAction(NovelDetailAction.Refresh)

        assertEquals(Chapters, viewModel.uiState.value.chapters)
        assertFalse(viewModel.uiState.value.chaptersFailed)
    }

    @Test
    fun resettingANovelOverrideRestoresTheAccountSortAndKeepsTheSearch() = runTest {
        val state = viewModel.uiState
        val defaults = InheritedView.copy(sortBy = ChapterSort.ADDED_AT, sortDirection = ChapterDirection.DESC)
        viewModel.onAction(NovelDetailAction.ShowFilters(true))
        viewModel.onAction(NovelDetailAction.ApplyView(false, defaults, keepOpen = true))

        val effective = requireNotNull(state.value.savedView).effective
        viewModel.onAction(NovelDetailAction.ApplyView(true, effective, keepOpen = true))

        val byTitle = defaults.copy(sortBy = ChapterSort.TITLE)
        viewModel.onAction(NovelDetailAction.ApplyView(false, byTitle, keepOpen = true))
        viewModel.onAction(NovelDetailAction.ChangeFilter(state.value.filter.copy(query = "arra")))

        assertEquals(ChapterSort.TITLE, state.value.savedView?.overrides?.sortBy)
        assertEquals(ChapterSort.ADDED_AT, state.value.savedView?.account?.sortBy)
        assertFalse(state.value.ascending)

        viewModel.onAction(NovelDetailAction.ApplyView(false, InheritedView, keepOpen = true))
        viewModel.onAction(NovelDetailAction.RefreshProgress)

        assertTrue(state.value.filtersOpen)
        assertEquals(ChapterSort.ADDED_AT, state.value.filter.sortBy)
        assertEquals("arra", state.value.filter.query)
        assertEquals(listOf(30L), state.value.orderedChapters.map { it.id })
    }

    @Test
    fun extendingByTitleSelectsTheVisibleInterval() = runTest {
        viewModel.onAction(NovelDetailAction.ChapterTitlePattern("Chapitre %s"))
        viewModel.onAction(NovelDetailAction.ChangeFilter(ChapterListFilter(sortBy = ChapterSort.TITLE)))
        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Toggle(20L)))
        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.ExtendTo(30L)))

        assertEquals(listOf(30L, 10L, 20L, 40L), viewModel.uiState.value.orderedChapters.map { it.id })
        assertEquals(setOf(30L, 10L, 20L), viewModel.uiState.value.selection.selectedIds)
    }

    @Test
    fun dismissingAFilterPickerPreservesTheAppliedScopeAndSearch() = runTest {
        val state = viewModel.uiState
        viewModel.onAction(NovelDetailAction.ChangeFilter(state.value.filter.copy(query = "arra")))

        val original = state.value.savedView

        viewModel.onAction(NovelDetailAction.ShowFilters(true))
        viewModel.onAction(NovelDetailAction.ShowFilters(false))

        assertFalse(state.value.filtersOpen)
        assertEquals(original, state.value.savedView)
        assertEquals("arra", state.value.filter.query)
    }

    @Test
    fun applyingACombinedDraftWritesOneScopeAndReturnsToTheNovelView() = runTest {
        val state = viewModel.uiState
        val draft = requireNotNull(state.value.savedView).overrides.copy(bookmarkedOnly = true,
            sortBy = ChapterSort.TITLE)
        viewModel.onAction(NovelDetailAction.ShowFilters(true))
        viewModel.onAction(NovelDetailAction.ApplyView(false, draft))

        assertEquals(draft, state.value.savedView?.overrides)
        assertFalse(state.value.filtersOpen)
        assertEquals(listOf(30L), state.value.orderedChapters.map { it.id })
    }

    private fun shownAfter(filter: ChapterListFilter): List<Long> {
        viewModel.onAction(NovelDetailAction.ChangeFilter(filter))

        return viewModel.uiState.value.orderedChapters.map { it.id }
    }
}
