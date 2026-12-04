package com.novelrealm.mobile.ui.gif

import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val CAT = GifDto(id = "cat")
private val DOG = GifDto(id = "dog")

class GifPickerStateTest {

    @Test
    fun theFavoritesCollectionShowsTheFavoritesWithoutTileNorPaging() {
        val state = GifPickerState(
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
        val state = GifPickerState(query = "chat", favoritesView = true, results = listOf(CAT), favorites = listOf(DOG))

        assertFalse(state.showingFavorites)
        assertEquals(listOf(CAT), state.shownGifs)
        assertFalse(state.showsFavoritesTile)
    }

    @Test
    fun loadingAndErrorsOnlyCoverTheServerResults() {
        assertEquals(GifPickerContent.LOADING, GifPickerState(loading = true).content)
        assertEquals(GifPickerContent.ERROR, GifPickerState(error = "hors ligne").content)
        assertEquals(GifPickerContent.EMPTY, GifPickerState(favoritesView = true, loading = true).content)
    }

    @Test
    fun anEmptyGridStillShowsTheFavoritesTileOutsideASearch() {
        assertEquals(GifPickerContent.GRID, GifPickerState().content)
        assertEquals(GifPickerContent.EMPTY, GifPickerState(query = "zzz").content)
    }

    @Test
    fun isFavoriteMatchesGifsById() {
        val state = GifPickerState(favorites = listOf(CAT))

        assertTrue(state.isFavorite(GifDto(id = "cat", url = "autre")))
        assertFalse(state.isFavorite(DOG))
    }
}
