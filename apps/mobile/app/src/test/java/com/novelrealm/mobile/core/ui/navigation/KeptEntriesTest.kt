package com.novelrealm.mobile.core.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class KeptEntriesTest {

    private val retained = setOf("shell", "novel", "novel2")

    private fun kept(near: List<String>, shown: List<String>, composed: Set<String>) =
        keptEntries(near, shown, composed) { it in retained }

    @Test
    fun theShownRetainedScreenIsComposedEvenTheFirstTime() {
        val entries = kept(listOf("shell"), listOf("shell"), emptySet())

        assertEquals(listOf("shell"), entries)
    }

    @Test
    fun theShellStaysComposedUnderTheReaderOpenedFromANovel() {
        val near = listOf("shell", "novel", "reader")

        val entries = kept(near, listOf("reader"), setOf("shell", "novel"))

        assertEquals(listOf("shell", "novel"), entries)
    }

    @Test
    fun aCoveredScreenIsNeverComposedAfresh() {
        val near = listOf("shell", "novel", "reader")

        val entries = kept(near, listOf("reader"), setOf("shell"))

        assertEquals(listOf("shell"), entries)
    }

    @Test
    fun aScreenTooFarBelowTheTopIsLetGo() {
        val near = listOf("shell", "profile", "post")

        val entries = kept(near, listOf("post"), setOf("shell", "novel"))

        assertEquals(listOf("shell"), entries)
    }

    @Test
    fun aScreenLeavingTheStackStaysUntilItsTransitionEnds() {
        val entries = kept(listOf("shell"), listOf("shell", "novel"), setOf("shell", "novel"))

        assertEquals(listOf("shell", "novel"), entries)
    }

    @Test
    fun aScreenThatIsNotRetainedIsNeverKept() {
        val entries = kept(listOf("shell", "reader"), listOf("shell", "reader"), setOf("shell"))

        assertEquals(listOf("shell"), entries)
    }

    @Test
    fun theTopIsShownBeforeItsTransitionStarts() {
        val shown = shownEntries("novel", listOf("shell"))

        assertEquals(listOf("shell", "novel"), shown)
    }
}
