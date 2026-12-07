package com.novelrealm.mobile.core.ui.backstack

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

private data object Start : NavKey

private data class Page(val id: Long) : NavKey

private data object Search : NavKey

class RouteStackTest {

    private val stack = RouteStack(mutableListOf(Start), EntryHandles())

    @Test
    fun backNeverLeavesAnEmptyWindow() {
        stack.push(Page(1))

        stack.pop()

        val popped = stack.pop()

        assertFalse(popped)
        assertEquals(listOf(Start), stack.routes)
    }

    @Test
    fun aRouteOpenedTwiceKeepsTwoEntriesApart() {
        stack.push(Page(1))
        stack.push(Search)
        stack.push(Page(1))

        val keys = stack.places.map { it.contentKey }

        assertEquals(keys.distinct(), keys)
    }

    @Test
    fun aMoveBackToARoutePopsTheRoutesOverIt() {
        listOf(Page(1), Search, Page(2)).forEach(stack::push)

        stack.popTo(Search::class, inclusive = true)

        assertEquals(listOf(Start, Page(1)), stack.routes)
    }

    @Test
    fun aMoveBackToAMissingRouteLeavesTheStackAsItIs() {
        stack.push(Page(1))

        stack.popTo(Search::class)

        assertEquals(listOf(Start, Page(1)), stack.routes)
    }

    @Test
    fun aSingleTopRouteTakesThePlaceOfTheOneOfItsKindOnTop() {
        stack.push(Page(1))

        stack.pushSingleTop(Page(2))
        stack.pushSingleTop(Page(2))
        stack.pushSingleTop(Search)

        assertEquals(listOf(Start, Page(2), Search), stack.routes)
    }

    @Test
    fun anEntryKeepsItsHandleUntilItLeavesTheStack() {
        stack.push(Page(1))
        stack.handleOf(1)["key"] = "value"

        val kept = stack.handleOf(1).get<String>("key")
        stack.entries.forget(StackPlace(1, Page(1)).contentKey)

        assertEquals("value", kept)
        assertEquals(null, stack.handleOf(1).get<String>("key"))
    }
}
