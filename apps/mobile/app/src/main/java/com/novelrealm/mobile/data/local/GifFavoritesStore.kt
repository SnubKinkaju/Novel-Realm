package com.novelrealm.mobile.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val FILE_NAME = "novelrealm_gif_favorites"
private const val KEY_FAVORITES = "favorites"

/**
 * The favourite GIFs, kept on the device only, the most recent first.
 *
 * The whole [GifDto] is stored rather than its id: the trending and search results may never return a favourite again,
 * and an id alone could not show it.
 */
class GifFavoritesStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val json = Json { ignoreUnknownKeys = true }

    private val mutableFavorites = MutableStateFlow(readFavorites())
    val favorites: StateFlow<List<GifDto>> = mutableFavorites.asStateFlow()

    fun isFavorite(id: String): Boolean = mutableFavorites.value.any { it.id == id }

    fun toggle(gif: GifDto) {
        if (gif.id.isBlank()) return

        val current = mutableFavorites.value
        val next = if (current.any { it.id == gif.id }) {
            current.filterNot { it.id == gif.id }
        } else {
            listOf(gif) + current
        }

        mutableFavorites.value = next
        writeFavorites(next)
    }

    // Unreadable favourites, from a changed format or a corrupted file, start an empty list rather than break the
    // picker.
    private fun readFavorites(): List<GifDto> {
        val stored = storage.getString(KEY_FAVORITES, null) ?: return emptyList()

        return runCatching { json.decodeFromString<List<GifDto>>(stored) }.getOrDefault(emptyList())
    }

    private fun writeFavorites(value: List<GifDto>) {
        storage.edit { putString(KEY_FAVORITES, json.encodeToString(value)) }
    }
}
