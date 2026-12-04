package com.novelrealm.mobile.feature.reader.gif.picker

import androidx.compose.runtime.Immutable
import com.novelrealm.client.model.GifResponse

enum class GifPickerContent { LOADING, ERROR, EMPTY, GRID }

/**
 * The GIF picker: the trending GIFs or the results of [query], paged by the [nextPosition] cursor of the server, and
 * the favorites kept on the device. [favoritesView] is the collection opened from the favorites tile, purely local.
 */
@Immutable
data class GifPickerUiState(
    val query: String = "",
    val favoritesView: Boolean = false,
    val results: List<GifResponse> = emptyList(),
    val nextPosition: String = "",
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val favorites: List<GifResponse> = emptyList(),
) {
    val searching: Boolean get() = query.isNotBlank()

    /** A search leaves the favorites collection. */
    val showingFavorites: Boolean get() = favoritesView && !searching

    val shownGifs: List<GifResponse> get() = if (showingFavorites) favorites else results

    val canLoadMore: Boolean get() = !showingFavorites && nextPosition.isNotBlank()

    /** The first cell of the grid opens the favorites, outside a search and outside the collection itself. */
    val showsFavoritesTile: Boolean get() = !searching && !showingFavorites

    val content: GifPickerContent
        get() = when {
            loading && !showingFavorites -> GifPickerContent.LOADING
            error != null && !showingFavorites -> GifPickerContent.ERROR
            shownGifs.isEmpty() && !showsFavoritesTile -> GifPickerContent.EMPTY
            else -> GifPickerContent.GRID
        }

    fun isFavorite(gif: GifResponse): Boolean = favorites.any { it.id == gif.id }
}
