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
 * domain/src/main/java/tachiyomi/domain/manga/interactor/ReleasePattern.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.data.library.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

private const val DAYS_A_WEEK = 7

/** The days an edition is expected to release on. */
internal sealed interface ReleasePattern {

    /** The first expected release day after [date]. */
    fun nextAfter(date: LocalDate): LocalDate

    /** The last expected release day before [date]. */
    fun previousBefore(date: LocalDate): LocalDate

    /** The expected release day closest to [date], which a release on [date] stands in for. */
    fun nearest(date: LocalDate): LocalDate {
        val before = previousBefore(date.plusDays(1))
        val after = nextAfter(date.minusDays(1))

        // A release halfway between is taken as late, so the next check comes sooner
        return if (before.daysUntil(date) <= date.daysUntil(after)) before else after
    }

    /** Releases every [days] days, in step with [onSchedule]. */
    data class EveryDays(val days: Int, val onSchedule: LocalDate) : ReleasePattern {
        override fun nextAfter(date: LocalDate): LocalDate =
            date.plusDays((days - onSchedule.daysUntil(date).mod(days)).toLong())

        override fun previousBefore(date: LocalDate): LocalDate =
            date.minusDays(((onSchedule.daysUntil(date) - 1).mod(days) + 1).toLong())
    }

    data class Weekdays(val days: Set<DayOfWeek>) : ReleasePattern {
        override fun nextAfter(date: LocalDate): LocalDate =
            generateSequence(date.plusDays(1)) { it.plusDays(1) }.first { it.dayOfWeek in days }

        override fun previousBefore(date: LocalDate): LocalDate =
            generateSequence(date.minusDays(1)) { it.minusDays(1) }.first { it.dayOfWeek in days }

        // Release days are a day or two apart, so a release between them is more likely an extra than an early one
        override fun nearest(date: LocalDate) = date
    }

    /** Releases for [length] days in a row, every [every] days in step with [onSchedule]. */
    data class Batches(val every: Int, val onSchedule: LocalDate, val length: Int) : ReleasePattern {
        override fun nextAfter(date: LocalDate): LocalDate {
            val offset = onSchedule.daysUntil(date).mod(every)

            return date.plusDays((if (offset + 1 < length) 1 else every - offset).toLong())
        }

        override fun previousBefore(date: LocalDate): LocalDate {
            val dayBefore = date.minusDays(1)
            val offset = onSchedule.daysUntil(dayBefore).mod(every)

            return dayBefore.minusDays((offset - length + 1).coerceAtLeast(0).toLong())
        }
    }

    /** A pattern that repeats every month. */
    sealed interface Monthly : ReleasePattern {
        /** The release days in the month starting on [firstOfMonth]. */
        fun daysIn(firstOfMonth: LocalDate): List<LocalDate>

        override fun nextAfter(date: LocalDate): LocalDate =
            generateSequence(date.firstOfMonth()) { it.plusMonths(1) }
                .flatMap { daysIn(it).sorted() }
                .first { it > date }

        override fun previousBefore(date: LocalDate): LocalDate =
            generateSequence(date.firstOfMonth()) { it.minusMonths(1) }
                .flatMap { daysIn(it).sortedDescending() }
                .first { it < date }
    }

    /** Releases on [days] of every month, or a month's last day for those past it. */
    data class DaysOfMonth(val days: Set<Int>) : Monthly {
        override fun daysIn(firstOfMonth: LocalDate): List<LocalDate> {
            val lastDay = firstOfMonth.lastOfMonth().dayOfMonth

            return days.map { firstOfMonth.plusDays((it.coerceAtMost(lastDay) - 1).toLong()) }.distinct()
        }
    }

    /** Releases on [dayOfWeek] of the [week]th week of every month, or its last week for [LAST_WEEK]. */
    data class WeekdayOfMonth(val week: Int, val dayOfWeek: DayOfWeek) : Monthly {
        override fun daysIn(firstOfMonth: LocalDate): List<LocalDate> {
            if (week == LAST_WEEK) {
                val lastOfMonth = firstOfMonth.lastOfMonth()
                val daysBack = (lastOfMonth.dayOfWeek.value - dayOfWeek.value).mod(DAYS_A_WEEK)

                return listOf(lastOfMonth.minusDays(daysBack.toLong()))
            }

            val daysAhead = (dayOfWeek.value - firstOfMonth.dayOfWeek.value).mod(DAYS_A_WEEK)

            return listOf(firstOfMonth.plusDays((daysAhead + (week - 1) * DAYS_A_WEEK).toLong()))
        }
    }

    companion object {
        const val LAST_WEEK = -1

        private const val MIN_RELEASES = 4
        private const val MAX_WEEKDAYS = 3
        private const val COVERAGE = 0.8
        private const val DAY_OF_MONTH_TOLERANCE = 3
        private const val LAST_DAYS_FROM = 28
        private const val LONGEST_MONTH = 31
        private const val WEEKS_IN_EVERY_MONTH = 4
        private val MONTHLY_GAPS = 26..35
        private val TWICE_MONTHLY_GAPS = 12..18

        private const val BATCH_HISTORY = 40
        private const val BATCH_GAP = 2
        private const val BATCHES = 6
        private const val MIN_BATCHES = 3
        private const val BATCH_DRIFT = 4

        /**
         * Finds a calendar pattern a plain day interval can't follow in [days], newest first: a few fixed weekdays,
         * days or a weekday of the month, or releases in batches, which can take longer than [days] to show up in
         * [history]. They all need a few releases to be told apart from chance.
         */
        fun detect(days: List<LocalDate>, history: List<LocalDate>, medianGap: Int): ReleasePattern? {
            if (days.size < MIN_RELEASES) return null

            // Batches come first, since their days can look like a few weekdays or a monthly schedule
            return batches(history) ?: when (medianGap) {
                in MONTHLY_GAPS -> monthly(days)
                in TWICE_MONTHLY_GAPS -> twiceMonthly(days)
                else -> weekdays(days, medianGap)
            }
        }

        private fun monthly(days: List<LocalDate>): ReleasePattern? {
            val daysOfMonth = days.map { it.dayOfMonth }

            return when {
                daysOfMonth.max() - daysOfMonth.min() <= DAY_OF_MONTH_TOLERANCE -> DaysOfMonth(
                    setOf(daysOfMonth.median()),
                )

                // The last day of the month moves between the 28th and the 31st
                daysOfMonth.all { it >= LAST_DAYS_FROM } -> DaysOfMonth(setOf(LONGEST_MONTH))
                else -> weekdayOfMonth(days)
            }
        }

        private fun weekdayOfMonth(days: List<LocalDate>): ReleasePattern? {
            val dayOfWeek = days.mostCommon { it.dayOfWeek } ?: return null
            // A fifth week isn't in every month, so those days only count as the last week
            val week = days.mostCommon { (it.dayOfMonth - 1) / DAYS_A_WEEK + 1 }?.takeIf { it <= WEEKS_IN_EVERY_MONTH }
            val isLastWeek =
                days.count { it.dayOfMonth + DAYS_A_WEEK > it.lastOfMonth().dayOfMonth } >= days.size * COVERAGE

            return when {
                week != null -> WeekdayOfMonth(week, dayOfWeek)
                isLastWeek -> WeekdayOfMonth(LAST_WEEK, dayOfWeek)
                else -> null
            }
        }

        private fun twiceMonthly(days: List<LocalDate>): ReleasePattern? {
            val daysOfMonth = days.map { it.dayOfMonth }.sorted()
            val split = (1..<daysOfMonth.size).maxBy { daysOfMonth[it] - daysOfMonth[it - 1] }
            val halves = listOf(daysOfMonth.subList(0, split), daysOfMonth.subList(split, daysOfMonth.size))
            val apart = halves.none { it.size < 2 || it.last() - it.first() > DAY_OF_MONTH_TOLERANCE }

            return if (apart) DaysOfMonth(halves.map { it.median() }.toSet()) else null
        }

        private fun weekdays(days: List<LocalDate>, medianGap: Int): ReleasePattern? {
            val byFrequency = days.groupingBy { it.dayOfWeek }.eachCount().entries.sortedByDescending { it.value }
            val weekdays = mutableSetOf<DayOfWeek>()
            var covered = 0

            for ((dayOfWeek, count) in byFrequency) {
                if (covered >= days.size * COVERAGE) break

                weekdays += dayOfWeek
                covered += count
            }

            // One weekday is a weekly interval, an irregular schedule spreads over most of the week, and releasing on
            // several weekdays means more than one release a week
            val rejected = weekdays.size !in 2..MAX_WEEKDAYS || covered < days.size * COVERAGE ||
                medianGap > DAYS_A_WEEK / weekdays.size + 1

            return if (rejected) null else Weekdays(weekdays)
        }

        /** Runs of releases a day or two apart, starting at a steady interval and mostly longer than a day. */
        private fun batches(history: List<LocalDate>): ReleasePattern? {
            val recent = runsOf(history).takeLast(BATCHES)

            if (recent.size < MIN_BATCHES || recent.count { it.size > 1 } * 2 < recent.size) return null

            val gaps = recent.zipWithNext { older, newer -> older.first().daysUntil(newer.first()) }
            val every = gaps.median()
            val length = recent.map { it.first().daysUntil(it.last()) + 1 }.median()
            val steady = every >= length * 2 && gaps.none { abs(it - every) > every / BATCH_DRIFT }

            return if (steady) Batches(every, recent.last().first(), length) else null
        }

        private fun runsOf(history: List<LocalDate>): List<List<LocalDate>> {
            val runs = mutableListOf<MutableList<LocalDate>>()

            for (day in history.take(BATCH_HISTORY).asReversed()) {
                val run = runs.lastOrNull()

                if (run != null && run.last().daysUntil(day) <= BATCH_GAP) run += day else runs += mutableListOf(day)
            }

            return runs
        }

        private fun List<Int>.median() = sorted()[(size - 1) / 2]

        /** The most common key of [selector], if at least [COVERAGE] of the days share it. */
        private fun <T> List<LocalDate>.mostCommon(selector: (LocalDate) -> T): T? {
            val (key, count) = groupingBy(selector).eachCount().maxBy { it.value }

            return key.takeIf { count >= size * COVERAGE }
        }
    }
}

/** The whole days from this date to [other], negative when [other] comes first. */
internal fun LocalDate.daysUntil(other: LocalDate): Int = ChronoUnit.DAYS.between(this, other).toInt()

private fun LocalDate.firstOfMonth() = withDayOfMonth(1)

private fun LocalDate.lastOfMonth() = with(TemporalAdjusters.lastDayOfMonth())
