/*
 * Copyright 2015 Javier Tomás
 * Copyright 2024 Mihon Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Ported from Mihon (https://github.com/mihonapp/mihon) at commit 6770b88:
 * domain/src/test/java/tachiyomi/domain/manga/interactor/FetchIntervalTest.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.data.library.schedule

import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chapterlookup.GetChaptersByNovelId
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.networkNovel
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private val ZONE = ZoneOffset.UTC
private val START: Instant = Instant.parse("2020-01-01T00:00:00Z")
private val LATER: LocalDate = LocalDate.parse("2030-01-01")

class FetchIntervalTest {

    @Test
    fun theIntervalIsSevenDaysWithoutEnoughDistinctDays() {
        val sameDay = (1..50).map { START + Duration.ofDays(1) }

        assertEquals(7, interval(times(sameDay)))
        assertEquals(7, interval(times(sameDay, uploaded = false)))
    }

    @Test
    fun theIntervalFollowsTheRecentChapters() {
        val old = (1..5).map { START + Duration.ofDays(it * 7L) }
        val recent = (1..10).map { old.last() + Duration.ofDays(it.toLong()) }

        assertEquals(1, interval(times(old + recent)))
    }

    @Test
    fun aFewChaptersReadAShorterHistory() {
        val old = (1..3).map { START + Duration.ofDays(it * 7L) }
        val recent = (1..3).map { old.last() + Duration.ofDays(365L + it * 7L) }

        assertEquals(7, interval(times(old + recent)))
    }

    @Test
    fun chaptersOfOneOrTwoDaysGiveTheDefaultInterval() {
        val oneDay = (1..10).map { START + Duration.ofHours(10) }
        val twoDays = (1..2).map { START + Duration.ofDays(1) } + (1..5).map { START + Duration.ofDays(2) }

        assertEquals(7, interval(times(oneDay)))
        assertEquals(7, interval(times(twoDays)))
    }

    @Test
    fun dailyAndCloserReleasesGiveOneDay() {
        assertEquals(1, interval(times((1..20).map { START + Duration.ofDays(it.toLong()) })))
        assertEquals(1, interval(times((1..20).map { START + Duration.ofHours(15L * it) })))
        assertEquals(1, interval(times((1..5).map { START + Duration.ofHours(25L * it) }, uploaded = false)))
    }

    @Test
    fun releasesEveryTwoDaysOrJustBelowGiveTwoDays() {
        assertEquals(2, interval(times((1..20).map { START + Duration.ofDays(2L * it) })))
        assertEquals(2, interval(times((1..20).map { START + Duration.ofHours(43L * it) })))
    }

    @Test
    fun followsReleasesOnAFewFixedWeekdays() {
        val mondaysAndThursdays = generateSequence(LocalDate.parse("2019-12-02")) { it.plusDays(1) }
            .takeWhile { it <= LocalDate.parse("2020-01-20") }
            .filter { it.dayOfWeek == DayOfWeek.MONDAY || it.dayOfWeek == DayOfWeek.THURSDAY }
            .toList()
        val history = on(mondaysAndThursdays)

        assertEquals(ReleasePattern.Weekdays(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
            ReleaseSchedule.estimate(history, LocalDate.parse("2020-01-21")).pattern)
        assertEquals(LocalDate.parse("2020-01-23"), nextUpdate("2020-01-21", history))
    }

    @Test
    fun followsReleasesOnADayOfTheMonthOrItsLastDay() {
        val fifteenths = on(days("2019-09-15", "2019-10-15", "2019-11-14", "2019-12-15", "2020-01-16"), perDay = 2)
        val lastDays = on(days("2019-09-30", "2019-10-31", "2019-11-30", "2019-12-31", "2020-01-31"), perDay = 2)

        assertEquals(LocalDate.parse("2020-02-15"), nextUpdate("2020-01-20", fifteenths))
        assertEquals(LocalDate.parse("2020-02-29"), nextUpdate("2020-02-05", lastDays))
    }

    @Test
    fun followsReleasesOnTwoDaysOfTheMonth() {
        val history = on(days("2019-10-01", "2019-10-15", "2019-11-01", "2019-11-16", "2019-12-01", "2019-12-15",
            "2020-01-01", "2020-01-15"), perDay = 2)

        assertEquals(ReleasePattern.DaysOfMonth(setOf(1, 15)),
            ReleaseSchedule.estimate(history, LocalDate.parse("2020-01-20")).pattern)
        assertEquals(LocalDate.parse("2020-02-01"), nextUpdate("2020-01-20", history))
    }

    @Test
    fun followsReleasesOnAWeekdayOfTheMonthOrOfItsLastWeek() {
        val firstSaturdays = on(days("2019-09-07", "2019-10-05", "2019-11-02", "2019-12-07", "2020-01-04"), perDay = 2)
        val lastFridays = on(days("2019-09-27", "2019-10-25", "2019-11-29", "2019-12-27", "2020-01-31"), perDay = 2)

        assertEquals(LocalDate.parse("2020-02-01"), nextUpdate("2020-01-10", firstSaturdays))
        assertEquals(LocalDate.parse("2020-02-28"), nextUpdate("2020-02-03", lastFridays))
    }

    @Test
    fun followsReleasesInBatches() {
        // Three days of releases every three weeks
        val batches = every(21, "2019-09-02", "2019-12-16").flatMap { start -> (0..2L).map { start.plusDays(it) } }
        val before = on(batches.filter { it <= LocalDate.parse("2019-12-17") })

        assertEquals(LocalDate.parse("2019-12-18"), nextUpdate("2019-12-17", before, foundRelease = true))
        assertEquals(LocalDate.parse("2020-01-06"), nextUpdate("2019-12-18", on(batches), foundRelease = true))
    }

    @Test
    fun checksAgainAroundWhenAnEarlierBreakEnded() {
        // A season of weekly releases, a 98 day break, and another season
        val history = on(weekly("2019-01-02", "2019-03-27") + weekly("2019-07-03", "2019-09-25"))

        assertEquals(LocalDate.parse("2019-12-25"), nextUpdate("2019-12-20", history))
        assertEquals(LocalDate.parse("2020-01-01"), nextUpdate("2019-12-26", history))
    }

    @Test
    fun neverWaitsMoreThanTwentyEightDaysBetweenChecks() {
        val history = on(days("2019-09-30", "2019-10-31", "2019-11-30", "2019-12-31", "2020-01-31"), perDay = 2)

        assertEquals(LocalDate.parse("2020-02-28"), nextUpdate("2020-01-31", history, foundRelease = true))
    }

    @Test
    fun keepsCheckingOnTheExpectedDayAndKeepsItInTheWindowWhileNothingCame() {
        val history = on(weekly("2019-12-04", "2019-12-25"))

        assertEquals(LocalDate.parse("2020-01-01"), nextUpdate("2020-01-01", history))
        assertEquals(LocalDate.parse("2020-01-01"), nextUpdate("2020-01-02", history, expecting("2020-01-01")))
    }

    @Test
    fun countsFromAReleaseOnTheExpectedDay() {
        val history = on(weekly("2019-12-04", "2020-01-01"))

        assertEquals(LocalDate.parse("2020-01-08"), nextUpdate("2020-01-01", history, expecting("2020-01-01")))
    }

    @Test
    fun keepsTheScheduleAfterAnEarlyALateOrAnExtraRelease() {
        val dayBefore = on(weekly("2019-10-02", "2019-12-25") + LocalDate.parse("2019-12-31"))
        val shortlyBefore = on(weekly("2019-10-02", "2019-12-25") + LocalDate.parse("2019-12-30"))
        val late = on(weekly("2019-12-04", "2019-12-25") + LocalDate.parse("2020-01-03"))
        val extra = on(weekly("2019-10-02", "2020-01-01") + LocalDate.parse("2020-01-02"))
        val expected = LocalDate.parse("2020-01-08")

        assertEquals(expected, nextUpdate("2020-01-01", dayBefore, expecting("2020-01-01"), foundRelease = true))
        assertEquals(expected, nextUpdate("2019-12-30", shortlyBefore, expecting("2020-01-01"), foundRelease = true))
        assertEquals(expected, nextUpdate("2020-01-03", late, expecting("2020-01-01"), foundRelease = true))
        assertEquals(expected, nextUpdate("2020-01-02", extra, expecting("2020-01-08"), foundRelease = true))
    }

    @Test
    fun followsTheScheduleAgainWhenReleasesResumeAfterAHiatus() {
        val history = on(weekly("2019-09-11", "2019-10-02") + LocalDate.parse("2020-01-01"))

        assertEquals(LocalDate.parse("2020-01-08"),
            nextUpdate("2020-01-01", history, expecting("2020-01-22"), foundRelease = true))
    }

    @Test
    fun followsTheScheduleOnceReleasesKeepComingEarly() {
        val history = on(every(5, "2019-10-01", "2019-12-15") + every(5, "2019-12-19", "2019-12-29"))

        assertEquals(LocalDate.parse("2020-01-03"),
            nextUpdate("2019-12-29", history, expecting("2019-12-30"), foundRelease = true))
    }

    @Test
    fun keepsCheckingForAnOverdueReleaseWhileRecentOnesCameThatLate() {
        val history = on(afterGaps("2019-10-18", 6, 5, 8, 6, 5, 6, 8, 6, 5))

        // Due on the 18th from a median gap of 6, and gaps have run to 8
        assertEquals(LocalDate.parse("2019-12-20"), nextUpdate("2019-12-20", history, expecting("2019-12-18")))
    }

    @Test
    fun spreadsOutChecksDuringAHiatus() {
        assertEquals(LocalDate.parse("2020-01-22"), nextUpdate("2020-01-01", on(weekly("2019-09-11", "2019-10-02"))))
    }

    @Test
    fun ignoresChaptersDatedInTheFuture() {
        val history = on(weekly("2019-12-04", "2019-12-25") + LocalDate.parse("2020-06-01"))

        assertEquals(LocalDate.parse("2020-01-01"), nextUpdate("2020-01-01", history))
    }

    @Test
    fun theWindowSpansADayEachSideOfToday() {
        val window = FetchInterval.window(LocalDate.parse("2020-01-10"), ZONE)

        assertEquals(Instant.parse("2020-01-09T00:00:00Z"), window.start)
        assertEquals(Instant.parse("2020-01-11T00:00:00Z"), window.endInclusive)
    }

    @Test
    fun anIntervalSetByTheMemberKeepsItsPaceThroughALongSilence() = runTest {
        val lastUpdate = LocalDate.parse("2019-11-01").atStartOfDay(ZONE).toInstant()
        val novel = networkNovel().copy(id = 1, fetchInterval = -3,
            lastUpdate = kotlin.time.Instant.fromEpochMilliseconds(lastUpdate.toEpochMilli()))
        val interval = FetchInterval(GetChaptersByNovelId(ChapterRepository(DatabaseFixture.open().handler)))

        val update = interval.withFetchInterval(novel, FetchDay(LocalDate.parse("2020-01-02"), ZONE))
        val afterRelease = interval.withFetchInterval(novel, FetchDay(LocalDate.parse("2020-01-02"), ZONE), true)

        assertEquals(-3, update.fetchInterval)
        assertEquals(Instant.parse("2020-01-03T00:00:00Z").toEpochMilli(), update.nextUpdate?.toEpochMilliseconds())
        assertEquals(Instant.parse("2020-01-05T00:00:00Z").toEpochMilli(),
            afterRelease.nextUpdate?.toEpochMilliseconds())
    }

    private fun nextUpdate(today: String, history: ReleaseHistory, state: FetchPlan = FetchPlan(),
        foundRelease: Boolean = false): LocalDate {
        val next = FetchInterval.plan(state, history, FetchDay(LocalDate.parse(today), ZONE), foundRelease)

        return checkNotNull(next.nextUpdate).atZone(ZONE).toLocalDate()
    }

    private fun expecting(day: String) = FetchPlan(LocalDate.parse(day).atStartOfDay(ZONE).toInstant())

    private fun interval(history: ReleaseHistory): Int = ReleaseSchedule.estimate(history, LATER).interval

    private fun weekly(from: String, to: String) = every(7, from, to)

    private fun every(days: Long, from: String, to: String): List<LocalDate> =
        generateSequence(LocalDate.parse(from)) { it.plusDays(days) }.takeWhile { it <= LocalDate.parse(to) }.toList()

    private fun afterGaps(from: String, vararg gaps: Long): List<LocalDate> =
        gaps.toList().runningFold(LocalDate.parse(from)) { day, gap -> day.plusDays(gap) }

    private fun days(vararg days: String) = days.map(LocalDate::parse)

    /** The chapters of [days], [perDay] a day, each uploaded and found on its day. */
    private fun on(days: List<LocalDate>, perDay: Int = 1) = ReleaseHistory(days, days, days.size * perDay)

    /** Chapters at [times], found then and uploaded then unless not [uploaded]. */
    private fun times(times: List<Instant>, uploaded: Boolean = true): ReleaseHistory {
        val days = times.map { it.atZone(ZONE).toLocalDate() }

        return ReleaseHistory(if (uploaded) days else emptyList(), days, times.size)
    }
}
