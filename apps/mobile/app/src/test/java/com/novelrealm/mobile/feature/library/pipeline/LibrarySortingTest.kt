package com.novelrealm.mobile.feature.library.pipeline

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.preference.library.LibrarySort
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

private val DEFAULT = category(Category.UNCATEGORIZED_ID, "")
private val SUMMER = category(1, "Summer")

class LibrarySortingTest {

    private fun at(seconds: Long) = Instant.fromEpochSeconds(seconds)

    private fun sorted(items: List<LibraryItem>, sort: LibrarySort, seed: Int = 0): List<Long> {
        val category = category(1, "Shelf", sort = sort)

        return mapOf(category to items.map { it.id }).applySort(items.associateBy { it.id }, seed).getValue(category)
    }

    @Test
    fun theLastReadOrderPutsTheNovelReadLastFirstWhenDescending() {
        val items = listOf(libraryItem(1, "Never"), libraryItem(2, "Old", shelving = Shelving(lastRead = at(100))),
            libraryItem(3, "Recent", shelving = Shelving(lastRead = at(200))))

        assertEquals(listOf(3L, 2L, 1L), sorted(items, LibrarySort(LibrarySort.Type.LastRead,
            LibrarySort.Direction.Descending)))
        assertEquals(listOf(1L, 2L, 3L), sorted(items, LibrarySort(LibrarySort.Type.LastRead,
            LibrarySort.Direction.Ascending)))
    }

    @Test
    fun theTitleBreaksTiesIgnoringCase() {
        val items = listOf(libraryItem(1, "beta"), libraryItem(2, "Alpha"), libraryItem(3, "gamma"))

        assertEquals(listOf(2L, 1L, 3L), sorted(items, LibrarySort.default))
        assertEquals(listOf(2L, 1L, 3L), sorted(items, LibrarySort(LibrarySort.Type.TotalChapters,
            LibrarySort.Direction.Ascending)))
    }

    @Test
    fun theUnreadOrderKeepsTheNovelsWithUnreadChaptersFirstInBothDirections() {
        val items = listOf(libraryItem(1, "Done", Counts(total = 5, read = 5)),
            libraryItem(2, "Few", Counts(total = 5, read = 3)), libraryItem(3, "Many", Counts(total = 9)))

        assertEquals(listOf(3L, 2L, 1L), sorted(items, LibrarySort(LibrarySort.Type.UnreadCount,
            LibrarySort.Direction.Descending)))
        assertEquals(listOf(2L, 3L, 1L), sorted(items, LibrarySort(LibrarySort.Type.UnreadCount,
            LibrarySort.Direction.Ascending)))
    }

    @Test
    fun theRandomOrderHoldsForOneSeedAndChangesWithIt() {
        val items = (1L..20L).map { libraryItem(it, "Novel $it") }
        val random = LibrarySort(LibrarySort.Type.Random, LibrarySort.Direction.Ascending)

        assertEquals(sorted(items, random, seed = 7), sorted(items, random, seed = 7))
        assertNotEquals(sorted(items, random, seed = 7), sorted(items, random, seed = 8))
        assertEquals(items.map { it.id }.toSet(), sorted(items, random, seed = 7).toSet())
    }

    @Test
    fun theGroupingPutsANovelInEachOfItsCategoriesAndShowsTheDefaultOneOnlyWhenAsked() {
        val items = listOf(libraryItem(1, "Both", shelving = Shelving(listOf(1, 2))), libraryItem(2, "Loose"))
        val winter = category(2, "Winter")
        val categories = listOf(DEFAULT, SUMMER, winter)

        assertEquals(mapOf(DEFAULT to listOf(2L), SUMMER to listOf(1L), winter to listOf(1L)),
            items.applyGrouping(categories, showSystemCategory = true))
        assertEquals(mapOf(SUMMER to listOf(1L), winter to listOf(1L)),
            items.applyGrouping(categories, showSystemCategory = false))
    }
}
