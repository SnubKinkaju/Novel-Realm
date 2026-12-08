package com.novelrealm.mobile.core.ui.date

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTimeTest {
    private val day = LocalDay(LocalDate.parse("2026-12-06"), ZoneOffset.UTC)

    @Test
    fun dividersNameTheDayAndTheTimeInFrench() {
        assertEquals("Aujourd'hui 14:32", chatDividerLabel("2026-12-06T14:32:00Z", day))
        assertEquals("Hier 09:10", chatDividerLabel("2026-12-05T09:10:00Z", day))
        assertEquals("mardi 18:05", chatDividerLabel("2026-12-01T18:05:00Z", day))
        assertEquals("3 nov. 18:05", chatDividerLabel("2026-11-03T18:05:00Z", day))
        assertEquals("3 déc. 2025 18:05", chatDividerLabel("2025-12-03T18:05:00Z", day))
        assertEquals("", chatDividerLabel(null, day))
    }

    @Test
    fun theListShowsTheShortestUsefulTime() {
        assertEquals("14:32", chatListTime("2026-12-06T14:32:00Z", day))
        assertEquals("Hier", chatListTime("2026-12-05T09:10:00Z", day))
        assertEquals("mar.", chatListTime("2026-12-01T18:05:00Z", day))
        assertEquals("3 nov.", chatListTime("2026-11-03T18:05:00Z", day))
        assertEquals("3 déc. 2025", chatListTime("2025-12-03T18:05:00Z", day))
    }

    @Test
    fun theMenuSaysWhenAMessageWasSent() {
        assertEquals("Envoyé à 14:32", chatSentLabel("2026-12-06T14:32:00Z", day))
        assertEquals("Envoyé hier à 09:10", chatSentLabel("2026-12-05T09:10:00Z", day))
        assertEquals("Envoyé le 1 déc. à 18:05", chatSentLabel("2026-12-01T18:05:00Z", day))
        assertEquals("Envoi…", chatSentLabel(null, day))
        assertEquals("14:32", chatClock("2026-12-06T14:32:00Z", day))
    }
}
