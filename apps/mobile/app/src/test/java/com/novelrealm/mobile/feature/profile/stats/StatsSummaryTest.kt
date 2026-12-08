package com.novelrealm.mobile.feature.profile.stats

import com.novelrealm.client.model.MemberStatsResponse
import com.novelrealm.client.model.StatsDayResponse
import com.novelrealm.client.model.StatsMonthResponse
import com.novelrealm.client.model.StatsPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val HOURS = 24
private const val EVENING = 20
private const val LATE_NIGHT = 2
private const val MORNING = 9

class StatsSummaryTest {
    @Test
    fun theReadingMomentIsThePartOfTheDayWithTheMostChapters() {
        val hours = hours(MORNING to 3L, EVENING to 5L)

        assertEquals(ReadingMoment.Evening, readingMoment(hours))
    }

    @Test
    fun theNightRunsPastMidnight() {
        val hours = hours(23 to 2L, LATE_NIGHT to 4L, MORNING to 5L)

        assertEquals(ReadingMoment.Night, readingMoment(hours))
    }

    @Test
    fun noHourReadGivesNoReadingMoment() {
        assertNull(readingMoment(List(HOURS) { 0L }))
    }

    @Test
    fun theCalendarPutsItsFirstDayOnItsWeekday() {
        val wednesday = listOf(StatsDayResponse(2, "2026-12-02"), StatsDayResponse(0, "2026-12-03"))

        val calendar = calendar(wednesday)

        assertEquals(2, calendar.leadingBlank)
        assertEquals(listOf(2L, 0L), calendar.values)
    }

    @Test
    fun eachMonthBarIsNamedByItsInitialAndSaysItsCount() {
        val stats = stats(listOf(StatsMonthResponse(1, "2026-03"), StatsMonthResponse(12, "2026-04")))

        val bars = monthBars(stats)

        assertEquals(listOf("M", "A"), bars.map { it.label })
        assertEquals("mars 2026 : 1 chapitre", bars.first().description)
        assertEquals("Chapitres lus par mois, le plus en avril : 12 chapitres", monthsSummary(stats))
    }

    private fun hours(vararg counts: Pair<Int, Long>): List<Long> {
        val read = counts.toMap()

        return List(HOURS) { read[it] ?: 0L }
    }

    private fun stats(months: List<StatsMonthResponse>) = MemberStatsResponse(
        chaptersRead = months.sumOf { it.chapters }, currentStreak = null, days = null, genres = emptyList(),
        hours = null, longestStreak = null, months = months, novelsCompleted = 0, period = StatsPeriod.YEAR,
        readingDays = 0, topNovels = emptyList(), year = 2026,
    )
}
