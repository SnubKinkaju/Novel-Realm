package com.novelrealm.mobile.feature.updates.rows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

private val ORDER = listOf(10L, 20L, 30L, 40L, 50L)

class UpdatesSelectionTest {

    @Test
    fun aLongPressSelectsTheChaptersBetweenItAndTheSelection() {
        val first = UpdatesSelection().toggle(ORDER, 20, selected = true, fromLongPress = true)
        val range = first.toggle(ORDER, 40, selected = true, fromLongPress = true)
        val before = range.toggle(ORDER, 10, selected = true, fromLongPress = true)

        assertEquals(UpdatesSelection(setOf(20), 1, 1), first)
        assertEquals(UpdatesSelection(setOf(20, 30, 40), 1, 3), range)
        assertEquals(UpdatesSelection(setOf(10, 20, 30, 40), 0, 3), before)
    }

    @Test
    fun aTapMovesTheBoundsOfTheSelectionWithoutFillingTheGap() {
        val tapped = UpdatesSelection().toggle(ORDER, 20, selected = true, fromLongPress = true)
            .toggle(ORDER, 50, selected = true, fromLongPress = false)
        val shrunk = tapped.toggle(ORDER, 50, selected = false, fromLongPress = false)

        assertEquals(UpdatesSelection(setOf(20, 50), 1, 4), tapped)
        assertEquals(UpdatesSelection(setOf(20), 1, 1), shrunk)
        assertEquals(UpdatesSelection(setOf(20, 30, 50), 1, 4),
            tapped.toggle(ORDER, 30, selected = true, fromLongPress = true))
    }

    @Test
    fun allAndInvertFollowTheChaptersShown() {
        val some = UpdatesSelection(setOf(20, 30), 1, 2)

        assertEquals(ORDER.toSet(), some.all(ORDER).ids)
        assertEquals(setOf(10L, 40L, 50L), some.invert(ORDER).ids)
    }

    @Test
    fun aChapterNotShownOrAlreadyInItsStateChangesNothing() {
        val some = UpdatesSelection(setOf(20), 1, 1)

        assertSame(some, some.toggle(ORDER, 99, selected = true, fromLongPress = true))
        assertSame(some, some.toggle(ORDER, 20, selected = true, fromLongPress = false))
        assertSame(some, some.toggle(ORDER, 30, selected = false, fromLongPress = false))
    }
}
