package com.novelrealm.mobile.feature.explore.sourcefilter

import com.novelrealm.mobile.core.data.source.filter.Filter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterItemsTest {

    @Test
    fun tappingTheSortInUseTurnsItsDirectionAndAnotherKeepsTheCurrentOne() {
        val descending = Filter.Sort.Selection(1, ascending = false)

        assertTrue(sortAscending(null, 0))
        assertTrue(sortAscending(descending, 1))
        assertFalse(sortAscending(descending, 2))
        assertFalse(sortAscending(Filter.Sort.Selection(1, ascending = true), 1))
    }
}
