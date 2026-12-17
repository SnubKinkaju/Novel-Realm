package com.novelrealm.mobile.core.ui.selection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

private val ORDER = listOf(10L, 20L, 30L, 40L, 50L)

class SelectionSetTest {

    @Test
    fun aLongPressSelectsTheChaptersBetweenItAndTheSelection() {
        val first = SelectionSet<Long>().toggle(ORDER, 20, selected = true, fromLongPress = true)
        val range = first.toggle(ORDER, 40, selected = true, fromLongPress = true)
        val before = range.toggle(ORDER, 10, selected = true, fromLongPress = true)

        assertEquals(SelectionSet<Long>(setOf(20)), first)
        assertEquals(SelectionSet<Long>(setOf(20, 30, 40)), range)
        assertEquals(SelectionSet<Long>(setOf(10, 20, 30, 40)), before)
    }

    @Test
    fun aTapMovesTheBoundsOfTheSelectionWithoutFillingTheGap() {
        val tapped = SelectionSet<Long>().toggle(ORDER, 20, selected = true, fromLongPress = true)
            .toggle(ORDER, 50, selected = true, fromLongPress = false)
        val shrunk = tapped.toggle(ORDER, 50, selected = false, fromLongPress = false)

        assertEquals(SelectionSet<Long>(setOf(20, 50)), tapped)
        assertEquals(SelectionSet<Long>(setOf(20)), shrunk)
        assertEquals(SelectionSet<Long>(setOf(20, 30, 50)),
            tapped.toggle(ORDER, 30, selected = true, fromLongPress = true))
    }

    @Test
    fun allAndInvertFollowTheChaptersShown() {
        val some = SelectionSet<Long>(setOf(20, 30))

        assertEquals(ORDER.toSet(), some.all(ORDER).ids)
        assertEquals(setOf(10L, 40L, 50L), some.invert(ORDER).ids)
    }

    @Test
    fun aChapterNotShownOrAlreadyInItsStateChangesNothing() {
        val some = SelectionSet<Long>(setOf(20))

        assertSame(some, some.toggle(ORDER, 99, selected = true, fromLongPress = true))
        assertSame(some, some.toggle(ORDER, 20, selected = true, fromLongPress = false))
        assertSame(some, some.toggle(ORDER, 30, selected = false, fromLongPress = false))
    }

    @Test
    fun aLongPressFindsTheEdgeAgainAfterFilteringAndReordering() {
        val some = SelectionSet(setOf(20L, 50L))
        val order = listOf(40L, 30L, 20L)

        val range = some.toggle(order, 40L, selected = true, fromLongPress = true)

        assertEquals(setOf(20L, 30L, 40L, 50L), range.ids)
    }
}
