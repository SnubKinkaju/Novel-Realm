package com.novelrealm.mobile.feature.library.options

import com.novelrealm.client.model.LibraryBrowseSort
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SortOptionsTest {
    @Test
    fun tappingTheSelectedSortFlipsItsDirection() {
        val criteria = LibraryCriteria(sort = LibraryBrowseSort.LAST_READ, page = 2)

        val flipped = criteria.sortedBy(LibraryBrowseSort.LAST_READ)
        assertTrue(flipped.descending)
        assertEquals(0, flipped.page)
        assertFalse(flipped.sortedBy(LibraryBrowseSort.LAST_READ).descending)
    }

    @Test
    fun anotherSortKeepsTheCurrentDirection() {
        val criteria = LibraryCriteria(sort = LibraryBrowseSort.TITLE, descending = true)

        val next = criteria.sortedBy(LibraryBrowseSort.TOTAL_CHAPTERS)
        assertEquals(LibraryBrowseSort.TOTAL_CHAPTERS, next.sort)
        assertTrue(next.descending)
    }

    @Test
    fun eachTapOnRandomReshufflesInAscendingOrder() {
        val criteria = LibraryCriteria(sort = LibraryBrowseSort.ADDED, descending = true)

        val shuffled = criteria.sortedBy(LibraryBrowseSort.RANDOM, seed = 1)
        assertEquals(LibraryBrowseSort.RANDOM, shuffled.sort)
        assertFalse(shuffled.descending)
        assertEquals(2, shuffled.sortedBy(LibraryBrowseSort.RANDOM, seed = 2).seed)
    }
}
