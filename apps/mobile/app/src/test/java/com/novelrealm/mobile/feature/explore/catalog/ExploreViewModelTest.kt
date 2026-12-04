package com.novelrealm.mobile.feature.explore.catalog

import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.GenreResponse
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.core.data.catalog.FakeGenreApi
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.FollowedNovelsStore
import com.novelrealm.mobile.core.data.catalog.NovelFilter
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.novelPage
import com.novelrealm.mobile.core.data.catalog.novelResponse
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.feature.explore.filters.ExploreFilter
import com.novelrealm.mobile.feature.explore.filters.ExploreSort
import com.novelrealm.mobile.feature.explore.filters.ExploreStatus
import com.novelrealm.mobile.testing.MainDispatcherRule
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
private const val FOLLOWED_ID = 7L
private const val OTHER_ID = 8L
private const val TWO_SHOWINGS = 2
private const val TWO_PAGES = 2
private const val TOTAL_NOVELS = 3L
private const val UNREACHABLE_SERVER = "Impossible de joindre le serveur. Vérifie ta connexion."

private val DEFAULT_CATALOGUE = NovelFilter(sort = "recent")

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var catalogue: suspend (filter: NovelFilter, page: Int) -> PageResponseNovelResponse =
        { _, _ -> novelPage() }
    private val novelRequests = mutableListOf<NovelFilter>()

    private val novelApi = FakeNovelApi().apply {
        onSearch = { filter, page ->
            novelRequests += filter
            catalogue(filter, page)
        }
    }

    private var libraryReads = 0
    private val additions = mutableListOf<AddLibraryEntryRequest>()

    private val libraryApi = FakeLibraryEntryApi().apply {
        onList = {
            libraryReads += 1
            listOf(libraryEntry(followedNovel(FOLLOWED_ID)))
        }

        onAdd = { body ->
            additions += body
            libraryEntry(followedNovel(body.novelId))
        }
    }

    private val genreApi = FakeGenreApi()

    private fun createViewModel() =
        ExploreViewModel(NovelRepository(novelApi, genreApi), FollowedNovelsStore(LibraryRepository(libraryApi)))

    @Test
    fun theTabOpensOnTheDefaultCatalogueAndItsShowcase() = runTest {
        catalogue = { _, _ -> page(novel(1), novel(2)) }
        genreApi.onFindAll = { listOf(GenreResponse(FANTASY_ID, "Fantasy")) }

        val state = createViewModel().uiState.value

        assertEquals(
            listOf(DEFAULT_CATALOGUE, NovelFilter(sort = "recent"), NovelFilter(sort = "popularity")),
            novelRequests,
        )

        assertEquals(listOf(novel(1), novel(2)), state.novels)
        assertEquals(listOf(GenreResponse(FANTASY_ID, "Fantasy")), state.genres)
        assertEquals(listOf(novel(1), novel(2)), state.showcase.featured)
        assertTrue(state.showEditorial)
        assertFalse(state.isLoading)
    }

    @Test
    fun aSortReloadsTheCatalogueInThatOrder() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.SelectSort(ExploreSort.TITLE))

        assertEquals(NovelFilter(sort = "title"), novelRequests.last())
        assertTrue(viewModel.uiState.value.filter.isActive)
        assertFalse(viewModel.uiState.value.showEditorial)
    }

    @Test
    fun theSortAlreadyChosenSendsNoRequest() = runTest {
        val viewModel = createViewModel()
        val requests = novelRequests.size

        viewModel.onAction(ExploreAction.SelectSort(ExploreSort.DEFAULT))
        viewModel.onAction(ExploreAction.SelectStatus(ExploreStatus.ALL))

        assertEquals(requests, novelRequests.size)
    }

    @Test
    fun aStatusIsSentToTheServer() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.SelectStatus(ExploreStatus.COMPLETED))

        assertEquals(NovelFilter(status = NovelStatus.COMPLETED, sort = "recent"), novelRequests.last())
    }

    @Test
    fun choosingTheSelectedGenreAgainClearsIt() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.SelectGenre(FANTASY_ID))
        assertEquals(NovelFilter(genreId = FANTASY_ID, sort = "recent"), novelRequests.last())

        viewModel.onAction(ExploreAction.SelectGenre(FANTASY_ID))
        assertEquals(DEFAULT_CATALOGUE, novelRequests.last())
        assertNull(viewModel.uiState.value.filter.genreId)
    }

    @Test
    fun theSearchWaitsForTheLastKeystroke() = runTest {
        val viewModel = createViewModel()
        val requests = novelRequests.size

        viewModel.onAction(ExploreAction.ChangeQuery("du"))
        viewModel.onAction(ExploreAction.ChangeQuery("dune"))
        assertEquals(requests, novelRequests.size)

        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(requests + 1, novelRequests.size)
        assertEquals(NovelFilter(query = "dune", sort = "recent"), novelRequests.last())
    }

    @Test
    fun clearingTheFiltersRestoresTheDefaultCatalogueAndDropsThePendingSearch() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(ExploreAction.SelectSort(ExploreSort.RATING))
        viewModel.onAction(ExploreAction.SelectGenre(FANTASY_ID))
        viewModel.onAction(ExploreAction.ChangeQuery("dune"))

        viewModel.onAction(ExploreAction.ClearFilters)

        val requests = novelRequests.size
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(ExploreFilter(), viewModel.uiState.value.filter)
        assertEquals(DEFAULT_CATALOGUE, novelRequests.last())
        assertEquals(requests, novelRequests.size)
    }

    @Test
    fun aSlowAnswerToEarlierFiltersNeverReplacesTheCurrentCatalogue() = runTest {
        val viewModel = createViewModel()
        val titleAnswer = CompletableDeferred<PageResponseNovelResponse>()
        catalogue = { filter, _ -> if (filter.sort == "title") titleAnswer.await() else page(novel(1)) }

        viewModel.onAction(ExploreAction.SelectSort(ExploreSort.TITLE))
        viewModel.onAction(ExploreAction.SelectSort(ExploreSort.DEFAULT))
        titleAnswer.complete(page(novel(2)))

        assertEquals(ExploreSort.DEFAULT, viewModel.uiState.value.filter.sort)
        assertEquals(listOf(novel(1)), viewModel.uiState.value.novels)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun theNextPageAddsTheNovelsNotShownYet() = runTest {
        catalogue = { _, pageNumber ->
            if (pageNumber == 0) page(novel(1), novel(2), number = 0) else page(novel(2), novel(3), number = 1)
        }

        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.LoadMore)

        val state = viewModel.uiState.value
        assertEquals(listOf(novel(1), novel(2), novel(3)), state.novels)
        assertTrue(state.endReached)
        assertEquals(TOTAL_NOVELS, state.totalResults)
    }

    @Test
    fun noPageIsAskedPastTheLastOne() = runTest {
        catalogue = { _, _ -> page(novel(1), number = 0, pages = 1) }

        val viewModel = createViewModel()
        val requests = novelRequests.size

        viewModel.onAction(ExploreAction.LoadMore)

        assertEquals(requests, novelRequests.size)
    }

    @Test
    fun aFailedNextPageKeepsTheNovelsShown() = runTest {
        catalogue = { _, pageNumber ->
            if (pageNumber == 0) page(novel(1), number = 0) else throw IOException("timeout")
        }

        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.LoadMore)

        val state = viewModel.uiState.value
        assertEquals(listOf(novel(1)), state.novels)
        assertEquals(UNREACHABLE_SERVER, state.pageError)
        assertNull(state.error)
        assertFalse(state.isLoadingMore)
    }

    @Test
    fun aFailedFirstPageIsAnError() = runTest {
        catalogue = { _, _ -> throw IOException("timeout") }

        val state = createViewModel().uiState.value

        assertEquals(UNREACHABLE_SERVER, state.error)
        assertFalse(state.isLoading)
    }

    @Test
    fun eachShowingOfTheTabReadsTheLibraryAgain() = runTest {
        val viewModel = createViewModel()
        assertEquals(0, libraryReads)

        viewModel.onAction(ExploreAction.TabShown)
        viewModel.onAction(ExploreAction.TabShown)

        assertEquals(TWO_SHOWINGS, libraryReads)
        assertEquals(setOf(FOLLOWED_ID), viewModel.uiState.value.followedNovelIds)
    }

    @Test
    fun aHeartTappedOnACardFollowsTheNovel() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(ExploreAction.ToggleLibrary(OTHER_ID))

        assertEquals(setOf(OTHER_ID), viewModel.uiState.value.followedNovelIds)
        assertEquals(listOf(AddLibraryEntryRequest(novelId = OTHER_ID)), additions)
    }

    private fun novel(id: Long) = novelResponse(id)

    private fun page(vararg novels: NovelResponse, number: Int = 0, pages: Int = TWO_PAGES) =
        novelPage(*novels, number = number, pages = pages, total = TOTAL_NOVELS)
}
