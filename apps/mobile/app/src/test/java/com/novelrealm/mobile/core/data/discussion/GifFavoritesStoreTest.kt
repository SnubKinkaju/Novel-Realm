package com.novelrealm.mobile.core.data.discussion

import androidx.core.content.edit
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

private const val KEY_FAVORITES = "favorites"

class GifFavoritesStoreTest {

    private val preferences = InMemorySharedPreferences()

    @Test
    fun aFavouriteSavedWithoutItsEmptyFieldsIsReadBack() {
        preferences.edit { putString(KEY_FAVORITES, """[{"id":"cat","url":"https://gif/cat.gif"}]""") }

        val favorites = GifFavoritesStore(preferences).favorites.value

        assertEquals(listOf(gif(id = "cat", url = "https://gif/cat.gif")), favorites)
    }

    @Test
    fun aFavouriteIsKeptAcrossStoresAndRemovedByASecondToggle() {
        val cat = gif(id = "cat", url = "https://gif/cat.gif").copy(previewUrl = "https://gif/cat.png", width = 4)
        GifFavoritesStore(preferences).toggle(cat)

        val reopened = GifFavoritesStore(preferences)
        assertEquals(listOf(cat), reopened.favorites.value)

        reopened.toggle(cat)
        assertEquals(emptyList<Any>(), GifFavoritesStore(preferences).favorites.value)
    }
}
