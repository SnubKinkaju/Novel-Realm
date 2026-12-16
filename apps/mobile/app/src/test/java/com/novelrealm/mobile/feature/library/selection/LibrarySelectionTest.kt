package com.novelrealm.mobile.feature.library.selection

import org.junit.Assert.assertEquals
import org.junit.Test

private val PAGE = listOf(10L, 11L, 12L, 13L, 14L)

class LibrarySelectionTest {

    @Test
    fun aPressSelectsAndASecondPressReleases() {
        val selected = LibrarySelection().toggle(1, 11)

        assertEquals(setOf(11L), selected.ids)
        assertEquals(emptySet<Long>(), selected.toggle(1, 11).ids)
    }

    @Test
    fun aLongPressSelectsTheRangeFromTheLastPressInTheSameCategory() {
        val forward = LibrarySelection().toggle(1, 11).toggleRange(1, 13, PAGE)
        val backward = LibrarySelection().toggle(1, 13).toggleRange(1, 10, PAGE)

        assertEquals(setOf(11L, 12L, 13L), forward.ids)
        assertEquals(setOf(10L, 11L, 12L, 13L), backward.ids)
    }

    @Test
    fun aLongPressInAnotherCategoryOrOnASelectedNovelSelectsItAlone() {
        val elsewhere = LibrarySelection().toggle(1, 11).toggleRange(2, 13, PAGE)
        val selectedAgain = LibrarySelection().toggle(1, 11).toggleRange(1, 11, PAGE)

        assertEquals(setOf(11L, 13L), elsewhere.ids)
        assertEquals(setOf(11L), selectedAgain.ids)
    }

    @Test
    fun selectAllAddsThePageAndInvertTurnsItsNovelsOver() {
        val selected = LibrarySelection(setOf(99L, 10L))

        assertEquals(setOf(99L) + PAGE, selected.selectAll(PAGE).ids)
        assertEquals(setOf(99L, 11L, 12L, 13L, 14L), selected.invert(PAGE).ids)
    }
}
