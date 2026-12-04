package com.novelrealm.mobile.ui.explore.catalog

import com.novelrealm.mobile.data.remote.api.catalog.FakeNovelApi
import com.novelrealm.mobile.data.remote.api.library.FakeLibraryApi
import com.novelrealm.mobile.data.remote.dto.catalog.GenreDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.repository.catalog.NovelRepository
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.ui.explore.filters.ExploreFilters
import com.novelrealm.mobile.ui.explore.filters.ExploreSort
import com.novelrealm.mobile.ui.explore.filters.ExploreStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val FANTASY_ID = 3L
private const val TWO_PAGES = 2
private const val TOTAL_NOVELS = 3L
private const val UNREACHABLE_SERVER = "Impossible de joindre le serveur. Vérifie ta connexion."

private val DEFAULT_CATALOGUE = mapOf("sort" to "recent")

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var catalogue: suspend (filters: Map<String, String>, page: Int) -> PageDto<NovelDto> =
        { _, _ -> PageDto() }
    private val novelRequests = mutableListOf<Map<String, String>>()

    private val novelApi = FakeNovelApi().apply {
        onGetNovels = { filters, page ->
            novelRequests += filters
            catalogue(filters, page)
        }
    }

    private fun createViewModel() = ExploreViewModel(NovelRepository(novelApi), LibraryRepository(FakeLibraryApi()))

    @Test
    fun theTabOpensOnTheDefaultCatalogueAndItsShowcase() = runTest {
        catalogue = { _, _ -> page(novel(1), novel(2)) }
        novelApi.onGetGenres = { listOf(GenreDto(FANTASY_ID, "Fantasy")) }

        val state = createViewModel().state.value

        assertEquals(
            listOf(DEFAULT_CATALOGUE, mapOf("sort" to "recent"), mapOf("sort" to "popularity")),
            novelRequests,
        )
        assertEquals(listOf(novel(1), novel(2)), state.novels)
        assertEquals(listOf(GenreDto(FANTASY_ID, "Fantasy")), state.genres)
        assertEquals(listOf(novel(1), novel(2)), state.showcase.featured)
        assertTrue(state.showEditorial)
        assertFalse(state.isLoading)
    }

    @Test
    fun aSortReloadsTheCatalogueInThatOrder() = runTest {
        val viewModel = createViewModel()

        viewModel.onSortSelected(ExploreSort.TITLE)

        assertEquals(mapOf("sort" to "title"), novelRequests.last())
        assertTrue(viewModel.state.value.filters.isActive)
        assertFalse(viewModel.state.value.showEditorial)
    }

    @Test
    fun theSortAlreadyChosenSendsNoRequest() = runTest {
        val viewModel = createViewModel()
        val requests = novelRequests.size

        viewModel.onSortSelected(ExploreSort.DEFAULT)
        viewModel.onStatusSelected(ExploreStatus.ALL)

        assertEquals(requests, novelRequests.size)
    }

    @Test
    fun aStatusIsSentToTheServer() = runTest {
        val viewModel = createViewModel()

        viewModel.onStatusSelected(ExploreStatus.COMPLETED)

        assertEquals(mapOf("status" to "COMPLETED", "sort" to "recent"), novelRequests.last())
    }

    @Test
    fun choosingTheSelectedGenreAgainClearsIt() = runTest {
        val viewModel = createViewModel()

        viewModel.onGenreSelected(FANTASY_ID)
        assertEquals(mapOf("genreId" to "3", "sort" to "recent"), novelRequests.last())

        viewModel.onGenreSelected(FANTASY_ID)
        assertEquals(DEFAULT_CATALOGUE, novelRequests.last())
        assertNull(viewModel.state.value.filters.genreId)
    }

    @Test
    fun theSearchWaitsForTheLastKeystroke() = runTest {
        val viewModel = createViewModel()
        val requests = novelRequests.size

        viewModel.onQueryChange("du")
        viewModel.onQueryChange("dune")
        assertEquals(requests, novelRequests.size)

        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(requests + 1, novelRequests.size)
        assertEquals(mapOf("q" to "dune", "sort" to "recent"), novelRequests.last())
    }

    @Test
    fun clearingTheFiltersRestoresTheDefaultCatalogueAndDropsThePendingSearch() = runTest {
        val viewModel = createViewModel()
        viewModel.onSortSelected(ExploreSort.RATING)
        viewModel.onGenreSelected(FANTASY_ID)
        viewModel.onQueryChange("dune")

        viewModel.clearFilters()
        val requests = novelRequests.size
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(ExploreFilters(), viewModel.state.value.filters)
        assertEquals(DEFAULT_CATALOGUE, novelRequests.last())
        assertEquals(requests, novelRequests.size)
    }

    @Test
    fun aSlowAnswerToEarlierFiltersNeverReplacesTheCurrentCatalogue() = runTest {
        val viewModel = createViewModel()
        val titleAnswer = CompletableDeferred<PageDto<NovelDto>>()
        catalogue = { filters, _ -> if (filters["sort"] == "title") titleAnswer.await() else page(novel(1)) }

        viewModel.onSortSelected(ExploreSort.TITLE)
        viewModel.onSortSelected(ExploreSort.DEFAULT)
        titleAnswer.complete(page(novel(2)))

        assertEquals(ExploreSort.DEFAULT, viewModel.state.value.filters.sort)
        assertEquals(listOf(novel(1)), viewModel.state.value.novels)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun theNextPageAddsTheNovelsNotShownYet() = runTest {
        catalogue = { _, pageNumber ->
            if (pageNumber == 0) page(novel(1), novel(2), number = 0) else page(novel(2), novel(3), number = 1)
        }
        val viewModel = createViewModel()

        viewModel.loadNextPage()

        val state = viewModel.state.value
        assertEquals(listOf(novel(1), novel(2), novel(3)), state.novels)
        assertTrue(state.endReached)
        assertEquals(TOTAL_NOVELS, state.totalResults)
    }

    @Test
    fun noPageIsAskedPastTheLastOne() = runTest {
        catalogue = { _, _ -> page(novel(1), number = 0, pages = 1) }
        val viewModel = createViewModel()
        val requests = novelRequests.size

        viewModel.loadNextPage()

        assertEquals(requests, novelRequests.size)
    }

    @Test
    fun aFailedNextPageKeepsTheNovelsShown() = runTest {
        catalogue = { _, pageNumber ->
            if (pageNumber == 0) page(novel(1), number = 0) else throw IOException("timeout")
        }
        val viewModel = createViewModel()

        viewModel.loadNextPage()

        val state = viewModel.state.value
        assertEquals(listOf(novel(1)), state.novels)
        assertEquals(UNREACHABLE_SERVER, state.pageError)
        assertNull(state.error)
        assertFalse(state.isLoadingMore)
    }

    @Test
    fun aFailedFirstPageIsAnError() = runTest {
        catalogue = { _, _ -> throw IOException("timeout") }

        val state = createViewModel().state.value

        assertEquals(UNREACHABLE_SERVER, state.error)
        assertFalse(state.isLoading)
    }

    private fun novel(id: Long) = NovelDto(id = id, title = "Roman $id")

    private fun page(vararg novels: NovelDto, number: Int = 0, pages: Int = TWO_PAGES) =
        PageDto(content = novels.toList(), page = number, totalPages = pages, totalElements = TOTAL_NOVELS)
}
