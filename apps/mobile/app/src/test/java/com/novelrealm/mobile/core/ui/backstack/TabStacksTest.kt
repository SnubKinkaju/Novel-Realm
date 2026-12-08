package com.novelrealm.mobile.core.ui.backstack

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

private data object Library : NavKey

private data object Explore : NavKey

private data object Profile : NavKey

private data class Task(val name: String) : NavKey

class TabStacksTest {

    private val tabs = TabStacks(listOf(Library, Explore, Profile), RouteStack(mutableListOf(Library), EntryHandles()))

    @Test
    fun aTabOpensOverTheFirstOne() {
        tabs.select(Explore)

        assertEquals(listOf(Library, Explore), tabs.shown.routes)
        assertEquals(Explore, tabs.current)
    }

    @Test
    fun aTabComesBackWithTheScreensItWasLeftOn() {
        tabs.select(Explore)
        tabs.shown.push(Task("manage"))

        tabs.select(Profile)
        tabs.select(Explore)

        assertEquals(listOf(Library, Explore, Task("manage")), tabs.shown.routes)
    }

    @Test
    fun aTabLeftAsideKeepsItsEntriesAtTheirPlaces() {
        tabs.select(Explore)
        tabs.shown.push(Task("manage"))

        tabs.select(Profile)

        assertEquals(listOf(StackPlace(0, Library), StackPlace(1, Profile), StackPlace(1, Explore),
            StackPlace(2, Task("manage"))), tabs.kept)
    }

    @Test
    fun theFirstTabForgetsTheScreensPushedOverItOnceLeft() {
        tabs.shown.push(Task("manage"))

        tabs.select(Explore)
        tabs.select(Library)

        assertEquals(listOf(Library), tabs.shown.routes)
    }

    @Test
    fun backToTheFirstTabForgetsTheTabLeft() {
        tabs.select(Explore)
        tabs.shown.push(Task("manage"))

        tabs.shown.pop()
        tabs.shown.pop()
        tabs.select(Explore)

        assertEquals(listOf(Library, Explore), tabs.shown.routes)
    }
}
