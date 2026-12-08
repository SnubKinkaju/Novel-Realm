package com.novelrealm.mobile.feature.explore.catalog

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.core.data.catalog.CatalogDisplayStore
import com.novelrealm.mobile.core.data.catalog.CatalogSearchFixture
import com.novelrealm.mobile.core.data.catalog.NovelFilter
import com.novelrealm.mobile.core.data.catalog.RecentQueryStore
import com.novelrealm.mobile.core.data.catalog.novelPage
import com.novelrealm.mobile.core.data.catalog.novelResponse
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.explore.filters.ExploreFilters
import com.novelrealm.mobile.feature.explore.filters.ExploreListing
import com.novelrealm.mobile.feature.explore.filters.ExploreSort
import com.novelrealm.mobile.feature.explore.filters.ExploreSorting
import com.novelrealm.mobile.feature.explore.filters.ExploreStatus
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val FANTASY_ID = 3L
private const val HORROR_ID = 7L
private const val PORTRAIT_COLUMNS = 3
private const val LANDSCAPE_COLUMNS = 6
private const val TWO_PAGES = 2
private const val TOTAL_NOVELS = 3L

private val DEFAULT_CATALOGUE = NovelFilter(sort = "popularity")

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val search = CatalogSearchFixture()
    private val storage = InMemorySharedPreferences()
    private val libraryStorage = InMemorySharedPreferences()
    private val history = RecentQueryStore(InMemorySharedPreferences(), null)

    private fun createViewModel(saved: SavedStateHandle = SavedStateHandle()) =
        ExploreViewModel(search.repository(), history, CatalogDisplayStore(storage),
            LibraryDisplayStore(libraryStorage), saved)

    @Test
    fun layoutRestoresTheOldKeyAndPersistsTheSelectedWireName() = runTest {
        storage.edit().putString("layout", "List").apply()

        val model = createViewModel()
        assertEquals(BrowseLayout.List, model.uiState.value.layout)

        model.onAction(ExploreAction.SetLayout(BrowseLayout.Comfortable))

        assertEquals(BrowseLayout.Comfortable, model.uiState.value.layout)
        assertEquals("Comfortable", storage.getString("layout", null))
        assertEquals(BrowseLayout.Comfortable, createViewModel().uiState.value.layout)
        storage.edit().putString("layout", "retired").apply()
        assertEquals(BrowseLayout.Compact, createViewModel().uiState.value.layout)
    }

    @Test
    fun opensOnlyThePopularCatalogue() = runTest {
        search.catalogue = { _, _ -> page(novel(1), novel(2)) }

        val state = createViewModel().uiState.value

        assertEquals(listOf(DEFAULT_CATALOGUE), search.novelRequests)
        assertEquals(listOf(novel(1), novel(2)), state.novels)
        assertFalse(state.searching)
        assertTrue(search.memberQueries.isEmpty())
    }

    @Test
    fun aFilterSavedByAnOlderVersionReturnsToThePopularListing() = runTest {
        val saved = SavedStateHandle(mapOf("filter" to """{"sort":"RATING","facets":{"genres":[3]}}"""))
        val model = createViewModel(saved)

        assertEquals(ExploreListing.POPULAR, model.uiState.value.filter.listing)
        assertEquals(listOf(DEFAULT_CATALOGUE), search.novelRequests)
    }

    @Test
    fun theRecentChipReloadsTheNewestFirst() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.SelectListing(ExploreListing.LATEST))

        assertEquals(NovelFilter(sort = "recent"), search.novelRequests.last())
        assertEquals(ExploreListing.LATEST, viewModel.uiState.value.filter.listing)
    }

    @Test
    fun theChipAlreadyChosenSendsNoRequest() = runTest {
        val viewModel = createViewModel()
        val requests = search.novelRequests.size

        viewModel.onAction(ExploreAction.SelectListing(ExploreListing.POPULAR))

        assertEquals(requests, search.novelRequests.size)
    }

    @Test
    fun editingTheFiltersSendsNothingUntilFilterIsPressed() = runTest {
        val viewModel = createViewModel()
        val requests = search.novelRequests.size
        val draft = ExploreFilters(setOf(FANTASY_ID), setOf(HORROR_ID), ExploreStatus.COMPLETED,
            ExploreSorting(ExploreSort.TITLE, ascending = true))

        viewModel.onAction(ExploreAction.EditFilters(draft))
        assertEquals(requests, search.novelRequests.size)
        assertEquals(ExploreListing.POPULAR, viewModel.uiState.value.filter.listing)

        viewModel.onAction(ExploreAction.ApplyFilters)

        assertEquals(NovelFilter(genres = setOf(FANTASY_ID), excludedGenres = setOf(HORROR_ID),
            status = NovelStatus.COMPLETED, sort = "title", ascending = true), search.novelRequests.last())
        assertEquals(3, viewModel.uiState.value.filter.activeFilters)
    }

    @Test
    fun resetClearsTheDraftAndKeepsTheAppliedFiltersUntilFilterIsPressed() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(ExploreAction.EditFilters(ExploreFilters(status = ExploreStatus.ONGOING)))
        viewModel.onAction(ExploreAction.ApplyFilters)

        viewModel.onAction(ExploreAction.ResetFilters)
        assertEquals(ExploreFilters(), viewModel.uiState.value.draft)
        assertEquals(ExploreStatus.ONGOING, viewModel.uiState.value.filter.filters.status)

        viewModel.onAction(ExploreAction.ApplyFilters)

        assertEquals(NovelFilter(sort = "popularity", ascending = false), search.novelRequests.last())
        assertEquals(ExploreListing.FILTERED, viewModel.uiState.value.filter.listing)
        assertEquals(0, viewModel.uiState.value.filter.activeFilters)
    }

    @Test
    fun aPresetChipClearsTheFiltersAsMihonDoes() = runTest {
        val model = createViewModel()
        model.onAction(ExploreAction.EditFilters(ExploreFilters(included = setOf(FANTASY_ID))))
        model.onAction(ExploreAction.ApplyFilters)

        model.onAction(ExploreAction.SelectListing(ExploreListing.LATEST))

        assertEquals(ExploreFilters(), model.uiState.value.filter.filters)
        assertEquals(ExploreFilters(), model.uiState.value.draft)
        assertEquals(NovelFilter(sort = "recent"), search.novelRequests.last())
    }

    @Test
    fun theSearchWaitsForTheLastKeystroke() = runTest {
        val viewModel = createViewModel()
        val requests = search.novelRequests.size

        viewModel.onAction(ExploreAction.ChangeQuery("du"))
        viewModel.onAction(ExploreAction.ChangeQuery("dune"))
        assertEquals(requests, search.novelRequests.size)

        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(requests + 1, search.novelRequests.size)
        assertEquals(NovelFilter(query = "dune", sort = "popularity"), search.novelRequests.last())
    }

    @Test
    fun closingSearchRestoresBothLoadedPagesAndCancelsThePendingQuery() = runTest {
        search.catalogue = { _, index -> page(novel(index.toLong() + 1), number = index) }

        val viewModel = createViewModel()
        viewModel.onAction(ExploreAction.LoadMore)

        val requests = search.novelRequests.size
        viewModel.onAction(ExploreAction.Search(true))
        viewModel.onAction(ExploreAction.ChangeQuery("dune"))
        viewModel.onAction(ExploreAction.Search(false))
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(listOf(novel(1), novel(2)), viewModel.uiState.value.novels)
        assertEquals(requests, search.novelRequests.size)
        assertFalse(viewModel.uiState.value.searching)
        assertTrue(viewModel.uiState.value.endReached)
    }

    @Test
    fun aSlowAnswerToEarlierFiltersNeverReplacesTheCurrentCatalogue() = runTest {
        val delayed = CompletableDeferred<PageResponseNovelResponse>()
        search.catalogue = { filter, _ -> if (filter.sort == "recent") delayed.await() else page(novel(1)) }

        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.SelectListing(ExploreListing.LATEST))
        viewModel.onAction(ExploreAction.EditFilters(ExploreFilters(setOf(FANTASY_ID))))
        viewModel.onAction(ExploreAction.ApplyFilters)
        viewModel.onAction(ExploreAction.SelectListing(ExploreListing.POPULAR))
        delayed.complete(page(novel(2)))

        assertEquals(ExploreListing.POPULAR, viewModel.uiState.value.filter.listing)
        assertEquals(listOf(novel(1)), viewModel.uiState.value.novels)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun theNextPageAddsTheNovelsNotShownYet() = runTest {
        search.catalogue = { _, pageNumber ->
            if (pageNumber == 0) page(novel(1), novel(2), number = 0) else page(novel(2), novel(3), number = 1)
        }

        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.LoadMore)

        val state = viewModel.uiState.value
        assertEquals(listOf(novel(1), novel(2), novel(3)), state.novels)
        assertTrue(state.endReached)
        assertEquals(TWO_PAGES, state.nextPage)
    }

    @Test
    fun noPageIsAskedPastTheLastOne() = runTest {
        search.catalogue = { _, _ -> page(novel(1), number = 0, pages = 1) }

        val viewModel = createViewModel()
        val requests = search.novelRequests.size

        viewModel.onAction(ExploreAction.LoadMore)

        assertEquals(requests, search.novelRequests.size)
    }

    @Test
    fun aFailedNextPageKeepsTheNovelsShown() = runTest {
        search.catalogue = { _, pageNumber ->
            if (pageNumber == 0) page(novel(1), number = 0) else throw IOException("timeout")
        }

        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.LoadMore)

        val state = viewModel.uiState.value
        assertEquals(listOf(novel(1)), state.novels)
        assertEquals(ApiResult.Error(null, "timeout"), state.pageError)
        assertNull(state.error)
        assertFalse(state.isLoadingMore)
    }

    @Test
    fun aFailedFirstPageIsAnError() = runTest {
        search.catalogue = { _, _ -> throw IOException("timeout") }

        val state = createViewModel().uiState.value

        assertEquals(ApiResult.Error(null, "timeout"), state.error)
        assertFalse(state.isLoading)
    }

    @Test
    fun aNewKeystrokeCancelsTheOldPageBeforeTheDebounceExpires() = runTest {
        val viewModel = createViewModel()
        val stale = CompletableDeferred<PageResponseNovelResponse>()
        search.catalogue = { filter, _ -> if (filter.query == "du") stale.await() else page(novel(2)) }
        viewModel.onAction(ExploreAction.ChangeQuery("du"))
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(251)
        viewModel.onAction(ExploreAction.ChangeQuery("dune"))
        stale.complete(page(novel(1)))
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(249)

        assertTrue(viewModel.uiState.value.novels.isEmpty())
        assertEquals("du", search.novelRequests.last().query)
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(2)

        assertEquals(listOf(novel(2)), viewModel.uiState.value.novels)
    }

    @Test
    fun memberSearchCancelsTheBookRequestAndKeepsOnlyCommittedTerms() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(ExploreAction.Search(true))
        viewModel.onAction(ExploreAction.ChangeQuery("Qa"))
        viewModel.onAction(ExploreAction.SelectTab(SearchTab.Readers))
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(251)

        assertEquals(listOf("Qa"), search.memberQueries)
        assertTrue(viewModel.uiState.value.readers.isEmpty())
        assertTrue(history.read().isEmpty())
        viewModel.onAction(ExploreAction.CommitQuery)
        viewModel.onAction(ExploreAction.ChangeQuery(""))

        assertEquals(listOf("Qa"), history.read())
        assertTrue(viewModel.uiState.value.showsSuggestions)
    }

    @Test
    fun theAppliedFiltersAndTheirDraftSurviveTheSavedState() = runTest {
        val saved = SavedStateHandle()
        val viewModel = createViewModel(saved)
        val filters = ExploreFilters(setOf(9L, FANTASY_ID), status = ExploreStatus.ONGOING)

        viewModel.onAction(ExploreAction.EditFilters(filters))
        viewModel.onAction(ExploreAction.ApplyFilters)

        val restored = createViewModel(saved).uiState.value
        assertEquals(filters, restored.filter.filters)
        assertEquals(filters, restored.draft)
    }

    @Test
    fun theGridTakesTheCoversPerRowOfTheLibraryAgainOnReturn() = runTest {
        val viewModel = createViewModel()
        assertEquals(GridColumns(), viewModel.uiState.value.columns)

        libraryStorage.edit().putInt("portrait-columns", PORTRAIT_COLUMNS)
            .putInt("landscape-columns", LANDSCAPE_COLUMNS).apply()
        viewModel.onAction(ExploreAction.ReadColumns)

        assertEquals(GridColumns(PORTRAIT_COLUMNS, LANDSCAPE_COLUMNS), viewModel.uiState.value.columns)
        assertEquals(LANDSCAPE_COLUMNS, viewModel.uiState.value.columns.count(landscape = true))
    }

    private fun novel(id: Long) = novelResponse(id)

    private fun page(vararg novels: NovelResponse, number: Int = 0, pages: Int = TWO_PAGES) =
        novelPage(*novels, number = number, pages = pages, total = TOTAL_NOVELS)
}
