package com.novelrealm.mobile.feature.library.tabs

import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTabsTest {
    private val summary = ShelfSummaryResponse(
        allCount = 4,
        categories = listOf(ShelfRowResponse(0, 7, "Sans étagère", 0), ShelfRowResponse(2, 8, "Classiques", 1)),
        shelfVersion = "order",
        uncategorizedCount = 3,
        unreadChapters = 10,
    )

    @Test
    fun scopesAndPersonalShelvesKeepSeparateIdentitiesEvenWithTheSameName() {
        val tabs = libraryTabs(summary)
        assertEquals(listOf(null, 7L, 8L), tabs.map { it.id })
        assertEquals(listOf(3L, 0L, 2L), tabs.map { it.count })
        assertEquals(listOf(UiText.Resource(R.string.library_default_shelf_label), UiText.Raw("Sans étagère"),
            UiText.Raw("Classiques")), tabs.map { it.label })
        assertEquals(listOf("uncategorized", "7", "8"), tabs.map { it.key.lowercase() })
    }

    @Test
    fun theUnshelvedTabAppearsOnlyWhenItsUnfilteredCountIsPositive() {
        val scopes = libraryTabs(summary.copy(uncategorizedCount = 0)).map { it.scope }
        assertEquals(listOf(ShelfScopeType.CATEGORY, ShelfScopeType.CATEGORY), scopes)
    }

    @Test
    fun theTabRowShowsOnlyWhenEnabledAndAShelfExists() {
        val alone = libraryTabs(null)

        assertTrue(showsTabRow(libraryTabs(summary), enabled = true))
        assertFalse(showsTabRow(libraryTabs(summary), enabled = false))
        assertFalse(showsTabRow(alone, enabled = true))
        assertTrue(showsTabRow(libraryTabs(summary.copy(uncategorizedCount = 0)).take(1), enabled = true))
    }

    @Test
    fun anEmptyLibraryExplainsEachUnfilteredScope() {
        val unshelved = LibraryCriteria(scope = ShelfScopeType.UNCATEGORIZED)
        val shelf = LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 7)

        assertEquals(UiText.Resource(R.string.library_empty), emptyTabMessage(LibraryCriteria()))
        assertEquals(UiText.Resource(R.string.library_shelf_empty), emptyTabMessage(unshelved))
        assertEquals(UiText.Resource(R.string.library_shelf_empty), emptyTabMessage(shelf))
    }

    @Test
    fun anEmptySearchOrStatusFilterShowsTheReason() {
        val shelf = LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 7)
        assertEquals(UiText.Resource(R.string.common_no_results_empty),
            emptyTabMessage(LibraryCriteria(query = "Dune")))
        assertEquals(UiText.Resource(R.string.library_no_matches_empty),
            emptyTabMessage(shelf.copy(status = ReadingStatus.PAUSED)))
    }
}
