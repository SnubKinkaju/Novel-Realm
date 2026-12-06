package com.novelrealm.mobile.core.data.library.display

import com.novelrealm.client.model.LibraryBrowseSort
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryDisplayStoreTest {
    private val storage = InMemorySharedPreferences()

    @Test
    fun reopeningRestoresTheCategoryAndEachCategoryKeepsItsOwnSort() {
        val store = LibraryDisplayStore(storage)
        val first = LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 3L, sort = LibraryBrowseSort.UNREAD)
        val last = first.copy(categoryId = 8L, descending = true, sort = LibraryBrowseSort.RANDOM, seed = 42,
            status = ReadingStatus.PAUSED)
        store.perCategorySort = true
        store.rememberCriteria(first)
        store.rememberCriteria(last)

        val restarted = LibraryDisplayStore(storage)
        assertEquals(last, restarted.lastCriteria())
        assertEquals(first, restarted.sortFor(first.copy(sort = LibraryBrowseSort.TITLE)))
    }

    @Test
    fun withoutPerCategorySortOneSortServesEveryCategory() {
        val store = LibraryDisplayStore(storage)
        val shelf = LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 3L)
        store.rememberCriteria(shelf.copy(sort = LibraryBrowseSort.LAST_READ, descending = true))

        val other = store.sortFor(LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 8L))
        assertEquals(LibraryBrowseSort.LAST_READ, other.sort)
        assertTrue(other.descending)
    }

    @Test
    fun aSortChosenWithoutPerCategorySortReplacesTheSortOfEveryCategory() {
        val store = LibraryDisplayStore(storage)
        val shelf = LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 3L)
        store.perCategorySort = true
        store.rememberCriteria(shelf.copy(sort = LibraryBrowseSort.TOTAL_CHAPTERS))
        store.perCategorySort = false
        store.rememberCriteria(shelf.copy(sort = LibraryBrowseSort.ADDED))

        store.perCategorySort = true
        assertEquals(LibraryBrowseSort.ADDED, store.sortFor(shelf).sort)
    }

    @Test
    fun aCategoryWithoutItsOwnSortStartsFromTheSharedOne() {
        storage.edit().putBoolean("per-category-sort", true).putString("sort-global", "UNREAD")
            .putBoolean("descending-global", true).putString("sort-8", "TITLE").apply()
        val store = LibraryDisplayStore(storage)

        assertTrue(store.sortFor(LibraryCriteria(categoryId = 3L)).descending)
        assertFalse(store.sortFor(LibraryCriteria(categoryId = 8L)).descending)
    }

    @Test
    fun aNewDeviceUsesCompactGridAndMihonOverlayDefaults() {
        val display = LibraryDisplayStore(storage).read()
        assertEquals(LibraryLayout.COMPACT, display.layout)
        assertEquals(false, display.coverPlay)
        assertEquals(false, display.tabCounts)
        assertEquals(true, display.unreadBadge)
    }

    @Test
    fun theDisplayIsReadBackAfterARestart() {
        val display = LibraryDisplay(layout = LibraryLayout.LIST, unreadBadge = false,
            tabCounts = true, coverPlay = true, portraitColumns = 4, landscapeColumns = 6)
        LibraryDisplayStore(storage).write(display)
        assertEquals(display, LibraryDisplayStore(storage).read())
    }

    @Test
    fun theListChosenBeforeTheOtherOptionsExistedIsKept() {
        storage.edit().putBoolean("list", true).apply()
        assertEquals(LibraryLayout.LIST, LibraryDisplayStore(storage).read().layout)
    }

    @Test
    fun hidingTheOldResumeRowKeepsTheCoverPlayButtonHidden() {
        storage.edit().putBoolean("resume-row", false).apply()

        assertEquals(false, LibraryDisplayStore(storage).read().coverPlay)
    }

    @Test
    fun theFourDisplayModesRoundTripIndependentlyOfOlderInstalledClients() {
        val store = LibraryDisplayStore(storage)
        LibraryLayout.entries.forEach { mode ->
            store.write(LibraryDisplay(layout = mode))
            assertEquals(mode, store.read().layout)
        }
    }

    @Test
    fun switchingFromListToDenseAndBackToGridSurvivesReopening() {
        val store = LibraryDisplayStore(storage)
        store.write(LibraryDisplay(layout = LibraryLayout.LIST))
        store.write(store.read().copy(layout = LibraryLayout.DENSE))

        assertEquals(LibraryLayout.DENSE, LibraryDisplayStore(storage).read().layout)
        store.write(store.read().copy(layout = LibraryLayout.GRID))
        assertEquals(LibraryLayout.GRID, LibraryDisplayStore(storage).read().layout)
    }
}
