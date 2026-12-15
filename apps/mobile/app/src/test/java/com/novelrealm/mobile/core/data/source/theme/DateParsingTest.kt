package com.novelrealm.mobile.core.data.source.theme

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

private val PARIS = ZoneId.of("Europe/Paris")

class DateParsingTest {

    @Test
    fun aDateStartsItsDayInTheZoneGiven() {
        val format = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH)

        assertEquals(millis("2025-07-30T22:00:00Z"), format.tryParseDate("July 31, 2025", PARIS))
        assertEquals(millis("2025-07-31T00:00:00Z"), format.withZone(ZoneOffset.UTC).tryParseDate("July 31, 2025"))
    }

    @Test
    fun aDateAndATimeAreReadInTheZoneGivenWhateverOffsetTheyWrite() {
        val format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[xxx]")

        assertEquals(millis("2025-07-31T03:32:00Z"), format.tryParseDateTime("2025-07-31 05:32+09:00", PARIS))
    }

    @Test
    fun aZonedDateTimeKeepsItsOwnOffset() {
        val format = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")

        assertEquals(millis("2025-07-30T20:32:59Z"), format.tryParseZonedDateTime("2025-07-31T05:32:59+09:00"))
    }

    @Test
    fun anInstantReadsWithItsFractionAndItsOffset() {
        assertEquals(millis("2025-07-31T05:32:59.262Z"), tryParseInstant("2025-07-31T05:32:59.262915+00:00"))
        assertEquals(millis("2025-07-31T05:32:59Z"), tryParseInstant("2025-07-31T05:32:59Z"))
    }

    @Test
    fun anUnreadableOrMissingDateIsZero() {
        val format = DateTimeFormatter.ofPattern("yyyy-MM-dd")

        assertEquals(0L, format.tryParseDate("yesterday"))
        assertEquals(0L, format.tryParseDate(null))
        assertEquals(0L, tryParseInstant("2025-13-01T00:00:00Z"))
        assertEquals(0L, tryParseInstant(null))
    }

    private fun millis(instant: String): Long = Instant.parse(instant).toEpochMilli()
}
