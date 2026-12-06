package com.novelrealm.mobile.core.data.freshness

import org.junit.Assert.assertEquals
import org.junit.Test

class FreshnessTest {
    @Test
    fun aLoadStaysFreshForItsWindow() {
        var now = 1_000L
        val freshness = Freshness { now }
        val seen = mutableListOf(freshness.fresh)

        freshness.loaded()
        now += RETURN_FRESH_MILLIS - 1
        seen += freshness.fresh
        now += 1
        seen += freshness.fresh

        assertEquals(listOf(false, true, false), seen)
    }

    @Test
    fun anInvalidatedLoadIsStaleAtOnce() {
        val freshness = Freshness { 1_000L }

        freshness.loaded()
        freshness.invalidate()

        assertEquals(false, freshness.fresh)
    }

    @Test
    fun aShorterWindowEndsSooner() {
        var now = 0L
        val freshness = Freshness(windowMillis = 10) { now }

        freshness.loaded()
        now = 10

        assertEquals(false, freshness.fresh)
    }
}
