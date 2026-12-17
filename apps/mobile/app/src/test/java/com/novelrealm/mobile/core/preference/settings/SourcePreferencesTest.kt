package com.novelrealm.mobile.core.preference.settings

import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.core.data.source.definition.ContentRating
import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import com.novelrealm.mobile.core.preference.store.Preference
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourcePreferencesTest {

    private val store = InMemoryPreferenceStore()
    private val preferences = SourcePreferences(store, deviceLanguage = "fr")

    @Test
    fun explorerStartsOnTheSitesOfSeveralLanguagesEnglishAndTheLanguageOfThePhone() {
        assertEquals(setOf(ALL_LANGUAGES, "en", "fr"), preferences.enabledLanguages.get())
        assertEquals(LibraryDisplayMode.CompactGrid, preferences.sourceDisplayMode.get())
        assertEquals(-1L, preferences.lastUsedSource.get())
    }

    @Test
    fun anExtensionIsRememberedByNameAndLanguageOnlyWhenTheyChange() {
        assertNull(preferences.extensionStub("lumiere"))

        preferences.rememberExtension("lumiere", "Lumière", "fr")
        preferences.rememberExtension("lumiere", "Lumière", "fr")

        assertEquals(ExtensionStub("lumiere", "Lumière", "fr"), preferences.extensionStub("lumiere"))
        assertEquals(setOf(Preference.appStateKey("extension_stub_lumiere")), store.getAll().keys)
    }

    @Test
    fun theContentFilterFollowsTheAccountUntilTheAccountIsDeleted() = runTest {
        val account = AccountKey("7")
        val hidden = setOf(ContentRating.ADULT, ContentRating.MIXED)
        val shown = mutableListOf<Set<ContentRating>>()

        backgroundScope.launch { preferences.hiddenRatingChanges.collect { shown += it } }
        runCurrent()
        preferences.onSessionStarted(account)
        preferences.hiddenRatings.set(hidden)
        runCurrent()
        preferences.onSessionEnded()
        runCurrent()
        preferences.onSessionStarted(account)
        runCurrent()

        assertEquals(listOf(emptySet(), hidden, emptySet(), hidden), shown)

        preferences.onSessionEnded()
        preferences.onAccountDeleted(account)
        preferences.onSessionStarted(account)

        assertEquals(emptySet<ContentRating>(), preferences.hiddenRatings.get())
    }

    @Test
    fun theDataAMigrationCarriesAreKeptAsMihonsBits() {
        assertEquals(MigrationFlag.entries.toSet(), preferences.migrationFlags.get())

        preferences.migrationFlags.set(setOf(MigrationFlag.Categories))

        assertEquals(setOf(MigrationFlag.Categories), preferences.migrationFlags.get())
        assertEquals(0b00011, MigrationFlag.toBit(MigrationFlag.entries.toSet()))
        assertEquals(setOf(MigrationFlag.Chapters), MigrationFlag.fromBit(0b00001))
    }
}
