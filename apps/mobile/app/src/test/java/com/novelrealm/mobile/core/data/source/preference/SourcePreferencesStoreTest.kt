package com.novelrealm.mobile.core.data.source.preference

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourcePreferencesStoreTest {

    private val storage = InMemorySharedPreferences()

    @Test
    fun byDefaultExplorerShowsTheSitesOfSeveralLanguagesEnglishAndTheLanguageOfTheDevice() {
        val store = SourcePreferencesStore(storage, deviceLanguage = "fr")

        assertEquals(setOf("all", "en", "fr"), store.enabledLanguages.value)
        assertEquals(emptySet<String>(), store.addedExtensions.value)
        assertEquals(emptySet<String>(), store.pinnedSources.value)
        assertEquals(emptySet<String>(), store.hiddenSources.value)
        assertNull(store.lastUsedSource.value)
    }

    @Test
    fun theChoicesOfTheMemberOutliveTheStore() {
        val store = SourcePreferencesStore(storage, deviceLanguage = "fr")

        store.setLanguageEnabled("en", enabled = false)
        store.setLanguageEnabled("ja", enabled = true)
        store.setExtensionAdded("chikari", added = true)
        store.setSourcePinned(42L, pinned = true)
        store.setSourceHidden(7L, hidden = true)
        store.setSourceHidden(7L, hidden = false)
        store.setLastUsedSource(42L)

        val reopened = SourcePreferencesStore(storage, deviceLanguage = "de")

        assertEquals(setOf("all", "fr", "ja"), reopened.enabledLanguages.value)
        assertEquals(setOf("chikari"), reopened.addedExtensions.value)
        assertEquals(setOf("42"), reopened.pinnedSources.value)
        assertEquals(emptySet<String>(), reopened.hiddenSources.value)
        assertEquals(42L, reopened.lastUsedSource.value)
    }

    @Test
    fun theNameAndLanguageOfAnExtensionOutliveTheStoreAndItsLastNameWins() {
        val store = SourcePreferencesStore(storage, deviceLanguage = "fr")

        store.rememberExtension("gone", "Old Name", "en")
        store.rememberExtension("gone", "Gone: a Site", "fr")

        val reopened = SourcePreferencesStore(storage, deviceLanguage = "fr")

        assertEquals(ExtensionStub("gone", "Gone: a Site", "fr"), reopened.extensionStub("gone"))
        assertNull(reopened.extensionStub("never"))
    }

    @Test
    fun theRetiredSitesAnEarlierVersionKeptAreForgottenWithTheirNamesAndTheOtherSitesStay() {
        val retired = listOf("fanfiction", "fanfiction-fr", "scribblehub")
        val editor = storage.edit().putStringSet("added_extensions", setOf("royalroad", "gone") + retired)

        (retired + "gone").forEach { editor.putString("extension_stub_$it", "en\u001FSite $it") }
        editor.apply()

        val store = SourcePreferencesStore(storage, deviceLanguage = "fr")

        assertEquals(setOf("royalroad", "gone"), store.addedExtensions.value)
        assertEquals(listOf(null, null, null), retired.map(store::extensionStub))
        assertEquals(ExtensionStub("gone", "Site gone", "en"), store.extensionStub("gone"))
    }

    @Test
    fun theRetiredSitesAreForgottenOnlyOnce() {
        SourcePreferencesStore(storage, deviceLanguage = "fr").setExtensionAdded("scribblehub", added = true)

        val reopened = SourcePreferencesStore(storage, deviceLanguage = "fr")

        assertEquals(setOf("scribblehub"), reopened.addedExtensions.value)
    }
}
