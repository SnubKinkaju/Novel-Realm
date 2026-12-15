package com.novelrealm.mobile.core.data.source.theme

import com.novelrealm.mobile.core.data.source.novel.SChapter
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Test

private val NOW = Instant.parse("2024-03-10T12:00:00Z")
private val CLOCK = Clock.fixed(NOW, ZoneOffset.UTC)

private val WORDS = RelativeDateWords(
    today = listOf("today"),
    yesterday = listOf("yesterday"),
    day = listOf("day", "gün"),
    hour = listOf("hour"),
    month = listOf("month", "ay"),
    duals = mapOf("يومين" to "2 أيام"),
)

private fun dayOf(date: String): Long = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

class ChapterDateReaderTest {

    private val reader = ChapterDateReader(ChapterDateFormat(), WORDS.copy(day = WORDS.day + "أيام"), CLOCK)

    @Test
    fun anAbsoluteDateIsReadWithThePatternOfTheSite() {
        assertEquals(dayOf("2024-01-02"), reader.read("January 2, 2024"))
    }

    @Test
    fun aFallbackPatternIsTriedAfterTheFirst() {
        val french = ChapterDateReader(ChapterDateFormat("d MMMM yyyy", "fr", fallback = listOf("dd/MM/yyyy")), WORDS)

        assertEquals(dayOf("2024-01-02"), french.read("2 janvier 2024"))
        assertEquals(dayOf("2024-02-03"), french.read("03/02/2024"))
    }

    @Test
    fun aRelativeDateCountsBackFromNow() {
        assertEquals(NOW.minus(2, ChronoUnit.DAYS).toEpochMilli(), reader.read("2 days ago"))
        assertEquals(NOW.minus(3, ChronoUnit.HOURS).toEpochMilli(), reader.read("3 hours ago"))
        assertEquals(dayOf("2024-03-10"), reader.read("Today"))
        assertEquals(dayOf("2024-03-09"), reader.read("yesterday at noon"))
    }

    @Test
    fun aMonthAndADayNoCalendarHoldsAreNoDate() {
        val withoutYear = ChapterDateReader(ChapterDateFormat(withoutYear = true), WORDS, CLOCK)

        assertEquals(0L, withoutYear.read("25/12"))
        assertEquals(0L, withoutYear.read("02/30"))
        assertEquals(dayOf("2023-12-25"), withoutYear.read("12/25"))
    }

    @Test
    fun anArabicDualHoldsItsNumber() {
        assertEquals(NOW.minus(2, ChronoUnit.DAYS).toEpochMilli(), reader.read("منذ يومين"))
    }

    @Test
    fun aWordInsideAnotherIsNoUnit() {
        val turkish = ChapterDateReader(ChapterDateFormat("d MMMM yyyy", "tr"), WORDS, CLOCK)

        assertEquals(dayOf("2024-05-03"), turkish.read("3 mayıs 2024"))
        assertEquals(NOW.minus(4, ChronoUnit.DAYS).toEpochMilli(), turkish.read("4 gün önce"))
    }

    @Test
    fun anUnreadableDateIsZero() {
        assertEquals(0L, reader.read("someday"))
        assertEquals(0L, reader.read(null))
    }

    @Test
    fun datesWithoutYearArePlacedInTheirYears() {
        val withoutYear = ChapterDateReader(ChapterDateFormat(withoutYear = true), WORDS, CLOCK)
        val chapters = listOf("03/01", "12/24", "11/02").map {
            SChapter(url = it, name = it, dateUpload = withoutYear.read(it))
        }

        val placed = withoutYear.placeInYears(chapters).map { it.dateUpload }

        assertEquals(listOf(dayOf("2024-03-01"), dayOf("2023-12-24"), dayOf("2023-11-02")), placed)
    }
}
