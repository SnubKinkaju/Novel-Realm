package com.novelrealm.mobile.app.startup

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val WAIT_MILLIS = 2_000L

class DeferredStartTest {

    private var starts = 0
    private val events = mutableListOf<String>()

    private fun TestScope.newStart() = DeferredStart(backgroundScope, WAIT_MILLIS) {
        starts++
        events += "start"
    }

    @Test
    fun theStartWaitsForTheFirstFrame() = runTest {
        val start = newStart().apply { launch() }

        advanceTimeBy(WAIT_MILLIS / 2)
        assertEquals(0, starts)

        start.onFirstFrame()
        runCurrent()

        assertEquals(1, starts)
    }

    @Test
    fun aProcessWithoutAnyFrameStartsOnceTheWaitIsOver() = runTest {
        newStart().launch()

        advanceTimeBy(WAIT_MILLIS + 1)

        assertEquals(1, starts)
    }

    @Test
    fun aSecondFrameStartsNothingMore() = runTest {
        val start = newStart().apply { launch() }

        start.onFirstFrame()
        runCurrent()
        start.onFirstFrame()
        advanceTimeBy(WAIT_MILLIS * 2)

        assertEquals(1, starts)
    }

    @Test
    fun whatFollowsTheStartWaitsForIt() = runTest {
        val start = newStart().apply { launch() }

        start.afterStart { events += "visible" }
        runCurrent()
        assertEquals(emptyList<String>(), events)

        start.onFirstFrame()
        runCurrent()
        start.afterStart { events += "visible again" }
        runCurrent()

        assertEquals(listOf("start", "visible", "visible again"), events)
    }
}
