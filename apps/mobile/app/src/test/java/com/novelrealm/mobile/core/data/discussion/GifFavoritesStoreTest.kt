package com.novelrealm.mobile.core.data.discussion

import androidx.core.content.edit
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val KEY_FAVORITES = "favorites"
private const val ALICE = "id/1"
private const val BOB = "id/2"

class GifFavoritesStoreTest {

    private val preferences = InMemorySharedPreferences()
    private val cat = gif(id = "cat", url = "https://gif/cat.gif")
    private val dog = gif(id = "dog", url = "https://gif/dog.gif")

    @Test
    fun aFavouriteSavedWithoutItsEmptyFieldsIsReadBack() {
        preferences.edit { putString(KEY_FAVORITES, """[{"id":"cat","url":"https://gif/cat.gif"}]""") }

        val favorites = GifFavoritesStore(preferences, ALICE).favorites.value

        assertEquals(listOf(gif(id = "cat", url = "https://gif/cat.gif")), favorites)
    }

    @Test
    fun aFavouriteIsKeptAcrossStoresAndRemovedByASecondToggle() {
        val cat = cat.copy(previewUrl = "https://gif/cat.png", width = 4)
        GifFavoritesStore(preferences, ALICE).toggle(ALICE, cat)

        val reopened = GifFavoritesStore(preferences, ALICE)
        assertEquals(listOf(cat), reopened.favorites.value)

        reopened.toggle(ALICE, cat)
        assertEquals(emptyList<Any>(), GifFavoritesStore(preferences, ALICE).favorites.value)
    }

    @Test
    fun aGifSavedFromAMessageUnderAnotherKeyIsRemovedFromThePickerByItsUrl() {
        val store = GifFavoritesStore(preferences, ALICE)
        val fromMessage = cat.copy(id = "url-0123")
        store.toggle(ALICE, fromMessage)

        val change = store.toggle(ALICE, cat)

        assertEquals(GifFavoriteChange(fromMessage.toStored(), favorite = false), change)
        assertEquals(emptyList<Any>(), store.favorites.value)
    }

    @Test
    fun anotherAccountAndASignedOutDeviceSeeNoneOfTheFavouritesOfTheFirst() {
        val store = GifFavoritesStore(preferences, ALICE)
        store.toggle(ALICE, cat)

        store.select(BOB)
        assertEquals(emptyList<Any>(), store.favorites.value)

        store.select(null)
        assertEquals(emptyList<Any>(), store.favorites.value)

        store.select(ALICE)
        assertEquals(listOf(cat), store.favorites.value)
    }

    @Test
    fun theLastToggleOfAGifIsTheOneQueued() {
        val store = GifFavoritesStore(preferences, ALICE)

        store.toggle(ALICE, cat)

        val last = store.toggle(ALICE, cat)

        assertEquals(listOf(last), store.pending(ALICE))
        assertEquals(false, last?.favorite)
    }

    @Test
    fun aRefusedRemovalPutsTheGifBackInItsPlace() {
        val store = GifFavoritesStore(preferences, ALICE)
        store.replace(ALICE, listOf(cat, dog))

        val removal = store.toggle(ALICE, cat)
        removal?.let { store.rollBack(ALICE, it) }

        assertEquals(listOf(cat, dog), store.favorites.value)
        assertEquals(emptyList<Any>(), store.pending(ALICE))
    }

    @Test
    fun theDeviceFavouritesGoToTheFirstAccountThatImportsThemAndLeaveTheDevice() {
        preferences.edit { putString(KEY_FAVORITES, """[{"id":"cat","url":"https://gif/cat.gif"}]""") }

        val store = GifFavoritesStore(preferences, ALICE)

        assertEquals(listOf(cat), store.deviceFavorites(ALICE))
        store.imported(ALICE)

        assertEquals(emptyList<Any>(), store.deviceFavorites(ALICE))
        assertEquals(emptyList<Any>(), store.deviceFavorites(BOB))
        assertNull(preferences.getString(KEY_FAVORITES, null))
    }
}
