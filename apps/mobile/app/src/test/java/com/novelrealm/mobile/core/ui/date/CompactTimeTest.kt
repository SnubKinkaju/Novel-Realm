package com.novelrealm.mobile.core.ui.date

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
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

        val expected = listOf(
            UiText.Resource(R.string.ui_date_just_now_label),
            UiText.Resource(R.string.ui_date_just_now_label),
            UiText.Plural(R.plurals.ui_date_compact_minute_count, 12),
            UiText.Plural(R.plurals.ui_date_compact_hour_count, 3),
            UiText.Plural(R.plurals.ui_date_compact_day_count, 2),
            UiText.Raw("28 nov."),
            UiText.Raw("1 déc. 2025"),
        )

        assertEquals(expected,
            ages.map { compactTimeLabel(it, now, ZoneOffset.UTC, frenchPatterns) })
    }

    @Test
    fun theFullDateOfAFocusedPostReadsInTheReadersZone() {
        val paris = ZoneOffset.ofHours(1)

        assertEquals(UiText.Resource(R.string.ui_date_full_time_label, listOf("15:32", "5 déc. 2026")),
            fullTimeLabel("2026-12-05T14:32:00Z", frenchPatterns, paris))
        assertEquals(UiText.Plural(R.plurals.ui_date_compact_minute_count, 12),
            compactTimeLabel("2026-12-05T14:20:00Z", frenchPatterns, Clock.fixed(now, paris)))
        assertEquals(UiText.Raw(""), fullTimeLabel("demain", frenchPatterns, paris))
    }
}
