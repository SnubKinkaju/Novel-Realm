package com.novelrealm.mobile.feature.reader.gif.picker

import com.novelrealm.mobile.core.data.discussion.gif
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val CAT = gif(id = "cat")
private val DOG = gif(id = "dog")

class GifPickerUiStateTest {

    @Test
    fun theFavoritesCollectionShowsTheFavoritesWithoutTileNorPaging() {
        val state = GifPickerUiState(
            favoritesView = true,
            results = listOf(CAT),
            nextPosition = "2",
            favorites = listOf(DOG),
        )

        assertTrue(state.showingFavorites)
        assertEquals(listOf(DOG), state.shownGifs)
        assertFalse(state.showsFavoritesTile)
        assertFalse(state.canLoadMore)
    }

    @Test
    fun aSearchLeavesTheFavoritesCollectionAndHidesTheTile() {
        val state =
            GifPickerUiState(query = "chat", favoritesView = true, results = listOf(CAT), favorites = listOf(DOG))

        assertFalse(state.showingFavorites)
        assertEquals(listOf(CAT), state.shownGifs)
        assertFalse(state.showsFavoritesTile)
    }

    @Test
    fun loadingAndErrorsOnlyCoverTheServerResults() {
        assertEquals(GifPickerContent.LOADING, GifPickerUiState(loading = true).content)
        assertEquals(GifPickerContent.ERROR, GifPickerUiState(error = "hors ligne").content)
        assertEquals(GifPickerContent.EMPTY, GifPickerUiState(favoritesView = true, loading = true).content)
    }

    @Test
    fun anEmptyGridStillShowsTheFavoritesTileOutsideASearch() {
        assertEquals(GifPickerContent.GRID, GifPickerUiState().content)
        assertEquals(GifPickerContent.EMPTY, GifPickerUiState(query = "zzz").content)
    }

    @Test
    fun isFavoriteMatchesGifsById() {
        val state = GifPickerUiState(favorites = listOf(CAT))

        assertTrue(state.isFavorite(gif(id = "cat", url = "autre")))
        assertFalse(state.isFavorite(DOG))
    }
}
