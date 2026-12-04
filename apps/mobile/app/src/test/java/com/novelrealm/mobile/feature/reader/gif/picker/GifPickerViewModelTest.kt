package com.novelrealm.mobile.ui.gif

import com.novelrealm.mobile.data.local.GifFavoritesStore
import com.novelrealm.mobile.data.remote.api.discussion.FakeGifApi
import com.novelrealm.mobile.data.remote.dto.discussion.GifAvailabilityDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifPageDto
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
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

private val CAT = GifDto(id = "cat", url = "https://gif/cat.gif")
private val DOG = GifDto(id = "dog", url = "https://gif/dog.gif")
private val OWL = GifDto(id = "owl", url = "https://gif/owl.gif")
private const val NEXT_POSITION = "page-2"
private const val FEATURED = "featured"

@OptIn(ExperimentalCoroutinesApi::class)
class GifPickerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val pages = mutableMapOf<Pair<String, String?>, GifPageDto>()
    private val queries = mutableListOf<String>()
    private var failing = false

    private val gifApi = FakeGifApi().apply {
        onAvailability = { GifAvailabilityDto(available = true) }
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
        pages[FEATURED to null] = GifPageDto(results = listOf(CAT, DOG), next = NEXT_POSITION)

        viewModel.open()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf(CAT, DOG), state.results)
        assertEquals(NEXT_POSITION, state.nextPosition)
        assertFalse(state.loading)
        assertEquals(GifPickerContent.GRID, state.content)
    }

    @Test
    fun typingSearchesOnlyTheQueryTheReaderStopsOn() = runTest {
        pages["chat" to null] = GifPageDto(results = listOf(CAT))
        viewModel.open()
        advanceUntilIdle()

        viewModel.setQuery("c")
        viewModel.setQuery("ch")
        viewModel.setQuery("chat")
        advanceTimeBy(SEARCH_DEBOUNCE_MILLIS - 1)
        runCurrent()
        assertEquals(listOf(FEATURED), queries)

        advanceUntilIdle()
        assertEquals(listOf(FEATURED, "chat"), queries)
        assertEquals(listOf(CAT), viewModel.state.value.results)
    }

    @Test
    fun loadMoreAppendsTheNextPageWithoutDuplicates() = runTest {
        pages[FEATURED to null] = GifPageDto(results = listOf(CAT, DOG), next = NEXT_POSITION)
        pages[FEATURED to NEXT_POSITION] = GifPageDto(results = listOf(DOG, OWL), next = "")
        viewModel.open()
        advanceUntilIdle()

        viewModel.loadMore()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf(CAT, DOG, OWL), state.results)
        assertFalse(state.canLoadMore)
        assertFalse(state.loadingMore)
    }

    @Test
    fun aServerFailureShowsItsMessageInPlaceOfTheGrid() = runTest {
        failing = true

        viewModel.open()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", state.error)
        assertEquals(GifPickerContent.ERROR, state.content)
    }

    @Test
    fun toggleFavoriteAddsTheGifToTheFavoritesAndKeepsItOnTheDevice() = runTest {
        viewModel.toggleFavorite(OWL)
        advanceUntilIdle()

        assertEquals(listOf(OWL), viewModel.state.value.favorites)
        assertTrue(viewModel.state.value.isFavorite(OWL))
        assertEquals(listOf(OWL), GifFavoritesStore(preferences).favorites.value)
    }

    @Test
    fun reopeningStartsAfreshOnTheTrendingGifs() = runTest {
        pages[FEATURED to null] = GifPageDto(results = listOf(CAT))
        viewModel.open()
        viewModel.setFavoritesView(true)
        viewModel.setQuery("chat")
        advanceUntilIdle()

        viewModel.open()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("", state.query)
        assertFalse(state.favoritesView)
        assertNull(state.error)
        assertEquals(listOf(CAT), state.results)
    }

    private fun page(query: String, position: String?): GifPageDto {
        queries += query

        if (failing) throw IOException()

        return pages[query to position] ?: GifPageDto()
    }
}
