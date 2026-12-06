package com.novelrealm.mobile.core.ui.date

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class CompactTimeTest {
    private val now = Instant.parse("2026-12-05T14:32:00Z")

    @Test
    fun theAgeOfAPostShortensAsXWritesItThenTurnsIntoADate() {
        val ages = listOf(
            now.plusSeconds(30), now.minusSeconds(59), now.minusSeconds(12 * 60), now.minusSeconds(3 * 3600),
            now.minusSeconds(2 * 86_400), now.minusSeconds(7 * 86_400), Instant.parse("2025-12-01T10:00:00Z"),
        )

        assertEquals(listOf("à l'instant", "à l'instant", "12 min", "3 h", "2 j", "28 nov.", "1 déc. 2025"),
            ages.map { compactTimeLabel(it, now, ZoneOffset.UTC) })
    }

    @Test
    fun theFullDateOfAFocusedPostReadsInTheReadersZone() {
        val paris = ZoneOffset.ofHours(1)

        assertEquals("15:32 · 5 déc. 2026", fullTimeLabel("2026-12-05T14:32:00Z", paris))
        assertEquals("12 min", compactTimeLabel("2026-12-05T14:20:00Z", Clock.fixed(now, paris)))
        assertEquals("", fullTimeLabel("demain", paris))
    }
}
