package com.novelrealm.mobile.feature.updates.loading

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdatesFreshnessTest {
    @Test
    fun aLoadStaysFreshForAMinute() {
        var now = 1_000L
        val freshness = UpdatesFreshness { now }
        val seen = mutableListOf(freshness.fresh)

        freshness.loaded()
        now += UPDATES_FRESH_MILLIS - 1
        seen += freshness.fresh
        now += 1
        seen += freshness.fresh

        assertEquals(listOf(false, true, false), seen)
    }

    @Test
    fun aNovelOrChapterOpenedFromTheListMakesItStale() {
        val freshness = UpdatesFreshness { 1_000L }

        freshness.loaded()
        freshness.invalidate()

        assertEquals(false, freshness.fresh)
    }
}
