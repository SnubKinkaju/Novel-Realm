package com.novelrealm.mobile.core.data.discussion

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.novelrealm.client.model.GifResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val FILE_NAME = "novelrealm_gif_favorites"
private const val KEY_FAVORITES = "favorites"

/**
 * The favourite GIFs, kept on the device only, the most recent first.
 *
 * The whole GIF is stored rather than its id: the trending and search results may never return a favourite again, and
 * an id alone could not show it.
 */
class GifFavoritesStore internal constructor(private val storage: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val json = Json { ignoreUnknownKeys = true }

    private val mutableFavorites = MutableStateFlow(readFavorites())
    val favorites: StateFlow<List<GifResponse>> = mutableFavorites.asStateFlow()

    fun isFavorite(id: String): Boolean = mutableFavorites.value.any { it.id == id }

    fun toggle(gif: GifResponse) {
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
    private fun readFavorites(): List<GifResponse> {
        val stored = storage.getString(KEY_FAVORITES, null) ?: return emptyList()

        return runCatching { json.decodeFromString<List<StoredGif>>(stored) }
            .map { favorites -> favorites.map { it.toGif() } }
            .getOrDefault(emptyList())
    }

    private fun writeFavorites(value: List<GifResponse>) {
        storage.edit { putString(KEY_FAVORITES, json.encodeToString(value.map { it.toStored() })) }
    }
}

/**
 * The format the favourites are saved in on the device. Its fields have defaults, which the encoder leaves out of the
 * JSON when a value equals them: the API model, whose fields are all required, could not read those entries back.
 */
@Serializable
private data class StoredGif(
    val id: String = "",
    val url: String = "",
    val previewUrl: String = "",
    val width: Int = 0,
    val height: Int = 0,
)

private fun StoredGif.toGif(): GifResponse =
    GifResponse(height = height, id = id, previewUrl = previewUrl, url = url, width = width)

private fun GifResponse.toStored(): StoredGif =
    StoredGif(id = id, url = url, previewUrl = previewUrl, width = width, height = height)
