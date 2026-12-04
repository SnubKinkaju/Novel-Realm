package com.novelrealm.mobile.core.ui.date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

private val NOW: Instant = Instant.parse("2026-03-12T15:00:00Z")
private val CLOCK: Clock = Clock.fixed(NOW, ZoneOffset.UTC)

class DateFormatterTest {

    @Test
    fun parseInstantReadsUtcAndOffsetTimestamps() {
        assertEquals(NOW, parseInstant("2026-03-12T15:00:00Z"))
        assertEquals(NOW, parseInstant("2026-03-12T17:00:00+02:00"))
    }

    @Test
    fun parseInstantReturnsNullForBlankOrMalformedText() {
        assertNull(parseInstant(null))
        assertNull(parseInstant(" "))
        assertNull(parseInstant("12 mars"))
    }

    @Test
    fun relativeDayLabelNamesTodayYesterdayThenTheFullDate() {
        assertEquals("Aujourd'hui", relativeDayLabel("2026-03-12T01:00:00Z", CLOCK))
        assertEquals("Hier", relativeDayLabel("2026-03-11T23:00:00Z", CLOCK))
        assertEquals("9 mars 2026", relativeDayLabel("2026-03-09T10:00:00Z", CLOCK))
    }

    @Test
    fun relativeDayLabelGroupsAnUnreadableDateWithTheOlderOnes() {
        assertEquals("Plus tôt", relativeDayLabel(null, CLOCK))
    }

    @Test
    fun timeAndDateLabelsFormatInTheGivenZoneAndStayEmptyWithoutDate() {
        assertEquals("15:00", timeLabel("2026-03-12T15:00:00Z", ZoneOffset.UTC))
        assertEquals("12 mars 2026", dateLabel("2026-03-12T15:00:00Z", ZoneOffset.UTC))
        assertEquals("", timeLabel(null, ZoneOffset.UTC))
        assertEquals("", dateLabel("", ZoneOffset.UTC))
    }

    @Test
    fun relativeTimeLabelCountsMinutesHoursThenDays() {
        assertEquals("il y a 12 min", relativeTimeLabel("2026-03-12T14:48:00Z", CLOCK))
        assertEquals("il y a 3 h", relativeTimeLabel("2026-03-12T11:30:00Z", CLOCK))
        assertEquals("il y a 4 j", relativeTimeLabel("2026-03-08T15:00:00Z", CLOCK))
    }

    @Test
    fun relativeTimeLabelShowsTheDateBeyondAWeek() {
        assertEquals("1 mars 2026", relativeTimeLabel("2026-03-01T15:00:00Z", CLOCK))
    }

    @Test
    fun relativeTimeLabelReadsAFutureTimestampAsJustNow() {
        assertEquals("à l'instant", relativeTimeLabel("2026-03-12T15:03:00Z", CLOCK))
        assertEquals("à l'instant", relativeTimeLabel("2026-03-12T15:00:00Z", CLOCK))
    }
}
