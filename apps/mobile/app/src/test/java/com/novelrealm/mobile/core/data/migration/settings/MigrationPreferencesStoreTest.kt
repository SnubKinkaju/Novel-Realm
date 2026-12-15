package com.novelrealm.mobile.core.data.migration.settings

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class MigrationPreferencesStoreTest {

    private val storage = InMemorySharedPreferences()

    @Test
    fun aFirstMigrationCarriesEverythingFromNoSourceSortedByName() {
        val store = MigrationPreferencesStore(storage)

        assertEquals(emptyList<Long>(), store.sources.value)
        assertEquals(MigrationFlag.entries.toSet(), store.flags.value)
        assertEquals(MigrationSortMode.Alphabetical to MigrationSortDirection.Ascending,
            store.sortMode.value to store.sortDirection.value)
        assertEquals(MigrationSearchSettings(), store.searchSettings.value)
    }

    @Test
    fun theChoicesOfAMigrationAreKeptForTheNext() {
        val store = MigrationPreferencesStore(storage)
        val search = MigrationSearchSettings(hideUnmatched = true, hideWithoutUpdates = false, deepSearch = true,
            prioritizeByChapters = true)

        store.setSources(listOf(3L, 1L, 2L))
        store.setFlags(setOf(MigrationFlag.Categories))
        store.setSortMode(MigrationSortMode.Total)
        store.setSortDirection(MigrationSortDirection.Descending)
        store.setSearchSettings(search)

        val next = MigrationPreferencesStore(storage)

        assertEquals(listOf(3L, 1L, 2L), next.sources.value)
        assertEquals(setOf(MigrationFlag.Categories), next.flags.value)
        assertEquals(MigrationSortMode.Total to MigrationSortDirection.Descending,
            next.sortMode.value to next.sortDirection.value)
        assertEquals(search, next.searchSettings.value)
    }
}
