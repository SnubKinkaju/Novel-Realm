package com.novelrealm.mobile.core.data.source.filter

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

private val OPTIONS = listOf(FilterOption("sort_popular", "views"), FilterOption("Les plus récents", "latest"))

class FilterOptionTest {

    @Test
    fun aSelectShowsTheLabelsAndSendsTheValueChosen() {
        val select = OptionSelect("sort", OPTIONS)

        select.state = 1

        assertArrayEquals(arrayOf("sort_popular", "Les plus récents"), select.values)
        assertEquals("latest", select.selectedValue())
    }

    @Test
    fun aSelectOutOfItsOptionsSendsNothing() {
        assertEquals("", OptionSelect("sort", emptyList()).selectedValue())
    }

    @Test
    fun aGroupSendsTheValuesOfTheBoxesTicked() {
        val group = OptionGroup("status", OPTIONS)

        group.state[1].state = true

        assertEquals(listOf("latest"), group.checkedValues())
    }
}
