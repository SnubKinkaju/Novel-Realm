package com.novelrealm.mobile.feature.library.cache

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFreshnessTest {
    @Test
    fun aLoadStaysFreshForAMinuteUnlessItIsInvalidated() {
        var now = 1_000L
        val freshness = LibraryFreshness { now }
        val seen = mutableListOf(freshness.fresh)

        freshness.loaded()
        now += LIBRARY_FRESH_MILLIS - 1
        seen += freshness.fresh
        now += 1
        seen += freshness.fresh
        freshness.loaded()
        freshness.invalidate()
        seen += freshness.fresh

        assertEquals(listOf(false, true, false, false), seen)
    }
}
