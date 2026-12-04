package com.novelrealm.mobile.feature.reader.gif.picker

import com.novelrealm.client.model.GifAvailabilityResponse
import com.novelrealm.client.model.GifPageResponse
import com.novelrealm.mobile.core.data.discussion.FakeGifApi
import com.novelrealm.mobile.core.data.discussion.GifFavoritesStore
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.discussion.gif
import com.novelrealm.mobile.core.data.discussion.gifPage
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private val CAT = gif(id = "cat", url = "https://gif/cat.gif")
private val DOG = gif(id = "dog", url = "https://gif/dog.gif")
private val OWL = gif(id = "owl", url = "https://gif/owl.gif")
private const val NEXT_POSITION = "page-2"
private const val FEATURED = "featured"

@OptIn(ExperimentalCoroutinesApi::class)
class GifPickerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val pages = mutableMapOf<Pair<String, String?>, GifPageResponse>()
    private val queries = mutableListOf<String>()
    private var failing = false

    private val gifApi = FakeGifApi().apply {
        onAvailability = { GifAvailabilityResponse(true) }
        onSearch = { query, cursor -> page(query, cursor) }
        onFeatured = { cursor -> page(FEATURED, cursor) }
    }

    private val preferences = InMemorySharedPreferences()
    private lateinit var viewModel: GifPickerViewModel

    @Before
    fun setUp() {
        viewModel = GifPickerViewModel(GifRepository(gifApi), GifFavoritesStore(preferences))
    }

    @Test
    fun openShowsTheTrendingGifsWithTheirNextCursor() = runTest {
        pages[FEATURED to null] = gifPage(listOf(CAT, DOG), next = NEXT_POSITION)

        viewModel.onAction(GifPickerAction.Open)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(CAT, DOG), state.results)
        assertEquals(NEXT_POSITION, state.nextPosition)
        assertFalse(state.loading)
        assertEquals(GifPickerContent.GRID, state.content)
    }

    @Test
    fun typingSearchesOnlyTheQueryTheReaderStopsOn() = runTest {
        pages["chat" to null] = gifPage(listOf(CAT))
        viewModel.onAction(GifPickerAction.Open)
        advanceUntilIdle()

        viewModel.onAction(GifPickerAction.ChangeQuery("c"))
        viewModel.onAction(GifPickerAction.ChangeQuery("ch"))
        viewModel.onAction(GifPickerAction.ChangeQuery("chat"))
        advanceTimeBy(SEARCH_DEBOUNCE_MILLIS - 1)
        runCurrent()
        assertEquals(listOf(FEATURED), queries)

        advanceUntilIdle()
        assertEquals(listOf(FEATURED, "chat"), queries)
        assertEquals(listOf(CAT), viewModel.uiState.value.results)
    }

    @Test
    fun loadMoreAppendsTheNextPageWithoutDuplicates() = runTest {
        pages[FEATURED to null] = gifPage(listOf(CAT, DOG), next = NEXT_POSITION)
        pages[FEATURED to NEXT_POSITION] = gifPage(listOf(DOG, OWL), next = "")
        viewModel.onAction(GifPickerAction.Open)
        advanceUntilIdle()

        viewModel.onAction(GifPickerAction.LoadMore)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(CAT, DOG, OWL), state.results)
        assertFalse(state.canLoadMore)
        assertFalse(state.loadingMore)
    }

    @Test
    fun aServerFailureShowsItsMessageInPlaceOfTheGrid() = runTest {
        failing = true

        viewModel.onAction(GifPickerAction.Open)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", state.error)
        assertEquals(GifPickerContent.ERROR, state.content)
    }

    @Test
    fun toggleFavoriteAddsTheGifToTheFavoritesAndKeepsItOnTheDevice() = runTest {
        viewModel.onAction(GifPickerAction.ToggleFavorite(OWL))
        advanceUntilIdle()

        assertEquals(listOf(OWL), viewModel.uiState.value.favorites)
        assertTrue(viewModel.uiState.value.isFavorite(OWL))
        assertEquals(listOf(OWL), GifFavoritesStore(preferences).favorites.value)
    }

    @Test
    fun reopeningStartsAfreshOnTheTrendingGifs() = runTest {
        pages[FEATURED to null] = gifPage(listOf(CAT))
        viewModel.onAction(GifPickerAction.Open)
        viewModel.onAction(GifPickerAction.ShowFavorites(visible = true))
        viewModel.onAction(GifPickerAction.ChangeQuery("chat"))
        advanceUntilIdle()

        viewModel.onAction(GifPickerAction.Open)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("", state.query)
        assertFalse(state.favoritesView)
        assertNull(state.error)
        assertEquals(listOf(CAT), state.results)
    }

    private fun page(query: String, position: String?): GifPageResponse {
        queries += query

        if (failing) throw IOException()

        return pages[query to position] ?: gifPage(emptyList())
    }
}
