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
 * domain/src/main/java/tachiyomi/domain/manga/interactor/ReleaseSchedule.kt
 * Modified for Novel Realm: java.time rather than kotlinx-datetime; the release days of a novel's chapters gathered
 * in a ReleaseHistory, which a test can give without chapters.
 */
package com.novelrealm.mobile.core.data.library.schedule

import com.novelrealm.mobile.core.data.chapter.Chapter
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Instant

/**
 * The days a novel released on, as the device saw them: [uploadDays] as its source dates its chapters, [fetchDays] as
 * the updates of the library found them, and its [chapterCount].
 */
data class ReleaseHistory(
    val uploadDays: List<LocalDate> = emptyList(),
    val fetchDays: List<LocalDate> = emptyList(),
    val chapterCount: Int = 0,
) {
    companion object {
        fun of(chapters: List<Chapter>, zone: ZoneId): ReleaseHistory = ReleaseHistory(
            uploadDays = chapters.mapNotNull { it.dateUpload?.dayIn(zone) },
            fetchDays = chapters.map { it.dateFetch.dayIn(zone) },
            chapterCount = chapters.size,
        )

        private fun Instant.dayIn(zone: ZoneId): LocalDate =
            java.time.Instant.ofEpochMilli(toEpochMilliseconds()).atZone(zone).toLocalDate()
    }
}

/** How often an edition releases, and so when to check it for the next release. */
internal data class ReleaseSchedule(
    /** Days between releases, which is what the fetch interval shows. */
    val interval: Int,
    /** The most recent release day, which the next ones are counted from. */
    val lastRelease: LocalDate?,
    val pattern: ReleasePattern,
    /** Days past the expected day a release can still come, from how late recent ones were. */
    val lateness: Int = 0,
    /** Whether checks spread out once releases stop coming, which a schedule set by the member does not. */
    val backsOff: Boolean = true,
    /** Lengths in days of earlier breaks in releases, which a break like a season's end is expected to last again. */
    val pastBreaks: List<Int> = emptyList(),
) {

    /** The next day to check for a release, as of [today]. Today counts, so a due release keeps being checked for. */
    fun nextCheck(today: LocalDate): LocalDate {
        val anchor = lastRelease ?: today
        val daysSinceRelease = anchor.daysUntil(today)
        val isOnBreak = backsOff && daysSinceRelease > interval * HIATUS_CYCLES
        // Around when earlier breaks ended, this one likely ends too, so the schedule is followed again
        val breakMayEnd = pastBreaks.any { daysSinceRelease in it - interval..it + interval }

        return if (isOnBreak && !breakMayEnd) checkDuringBreak(anchor, daysSinceRelease, today) else due(anchor, today)
    }

    /**
     * The next day to check after a check [today] found a release.
     *
     * The release is dated by its newest chapter, since a check can turn up one that came out on an earlier day. It
     * stands in for the expected day nearest to it, so an early, late or extra release leaves the schedule in place.
     */
    fun nextCheckAfterRelease(today: LocalDate): LocalDate {
        val release = lastRelease?.coerceAtMost(today) ?: today
        // What was found is out already, so checking again today would only find it again
        val next = pattern.nextAfter(pattern.nearest(release))

        return generateSequence(next, pattern::nextAfter).first { it > today }.cappedFrom(today)
    }

    // Past a few missed releases the schedule no longer holds, so checks spread out until it resumes
    private fun checkDuringBreak(anchor: LocalDate, daysSinceRelease: Int, today: LocalDate): LocalDate {
        val backedOff = backOff(daysSinceRelease)
        val next = anchor.plusDays((ceilDiv(daysSinceRelease, backedOff) * backedOff).toLong())
        val breakEnd = pastBreaks.map { anchor.plusDays((it - interval).toLong()) }.filter { it > today }.minOrNull()

        return minOf(next, breakEnd ?: next)
    }

    private fun due(anchor: LocalDate, today: LocalDate): LocalDate {
        val due = pattern.nextAfter(pattern.nearest(anchor))

        if (today in due..due.plusDays(lateness.toLong())) return today

        return generateSequence(due, pattern::nextAfter).first { it >= today }.cappedFrom(today)
    }

    // Months and batches can be further apart than a check should ever wait
    private fun LocalDate.cappedFrom(today: LocalDate): LocalDate =
        coerceAtMost(today.plusDays(FetchInterval.MAX_INTERVAL.toLong()))

    private fun backOff(daysSinceRelease: Int): Int {
        var backedOff = interval

        while (backedOff < FetchInterval.MAX_INTERVAL && daysSinceRelease > backedOff * HIATUS_CYCLES) {
            backedOff *= 2
        }

        return backedOff.coerceAtMost(FetchInterval.MAX_INTERVAL)
    }

    private fun ceilDiv(a: Int, b: Int) = -Math.floorDiv(-a, b)

    companion object {
        private const val DEFAULT_INTERVAL = 7
        private const val HIATUS_CYCLES = 4
        private const val MIN_RELEASES = 3
        private const val FEW_CHAPTERS = 8
        private const val FEW_CHAPTERS_RELEASES = 3
        private const val RECENT_RELEASES = 10
        private const val PHASE_RELEASES = 5
        // Three releases in five on the phase are enough to follow it
        private const val ON_PHASE = 3
        private const val OF_RELEASES = 5

        /** A schedule the member set to every [interval] days, counted from [lastRelease]. */
        fun fixed(interval: Int, lastRelease: LocalDate): ReleaseSchedule {
            val pattern = ReleasePattern.EveryDays(interval, onSchedule = lastRelease)

            return ReleaseSchedule(interval, lastRelease, pattern, backsOff = false)
        }

        /** Estimates the schedule from the recent release days of [history], by upload date or else fetch date. */
        fun estimate(history: ReleaseHistory, today: LocalDate): ReleaseSchedule {
            val recentReleases = if (history.chapterCount <= FEW_CHAPTERS) FEW_CHAPTERS_RELEASES else RECENT_RELEASES
            // Sources that date chapters ahead of their release would otherwise pull the schedule into the future
            val latestPlausibleDay = today.plusDays(1)
            val releaseDays = { days: List<LocalDate> ->
                days.filter { it <= latestPlausibleDay }.distinct().sortedDescending()
            }

            val uploadDays = releaseDays(history.uploadDays)
            val fetchDays = releaseDays(history.fetchDays)
            val known = uploadDays.takeIf { it.size >= MIN_RELEASES } ?: fetchDays.takeIf { it.size >= MIN_RELEASES }

            return known?.let { fromReleases(it, it.take(recentReleases)) } ?: run {
                val lastRelease = uploadDays.firstOrNull() ?: fetchDays.firstOrNull()
                val pattern = ReleasePattern.EveryDays(DEFAULT_INTERVAL, onSchedule = lastRelease ?: today)

                ReleaseSchedule(DEFAULT_INTERVAL, lastRelease, pattern)
            }
        }

        private fun fromReleases(history: List<LocalDate>, days: List<LocalDate>): ReleaseSchedule {
            val gaps = days.zipWithNext { newer, older -> older.daysUntil(newer) }.sorted()
            val medianGap = gaps[(gaps.size - 1) / 2]
            val detected = ReleasePattern.detect(days, history, medianGap)
            // Within a batch releases are a day apart, but it's the batches that come every so often
            val interval = ((detected as? ReleasePattern.Batches)?.every ?: medianGap)
                .coerceIn(1, FetchInterval.MAX_INTERVAL)

            return ReleaseSchedule(
                interval = interval,
                lastRelease = days.first(),
                pattern = detected ?: ReleasePattern.EveryDays(interval,
                    onSchedule = medianPhase(days.take(PHASE_RELEASES), interval)),
                lateness = (gaps.last() - interval).coerceIn(0, interval / 2),
                pastBreaks = history
                    .zipWithNext { newer, older -> older.daysUntil(newer) }
                    .filter { it > interval * HIATUS_CYCLES },
            )
        }

        /**
         * The release in [days], newest first, that the others land closest to in step with [interval], so one early
         * or late release doesn't shift the schedule. Ties go to the newest, which follows a schedule that moved.
         */
        private fun medianPhase(days: List<LocalDate>, interval: Int): LocalDate {
            val offset = { from: LocalDate, to: LocalDate ->
                from.daysUntil(to).mod(interval).let { minOf(it, interval - it) }
            }

            val phase = days.minBy { candidate -> days.sumOf { offset(candidate, it) } }
            val onPhase = days.count { offset(phase, it) == 0 }

            return if (onPhase * OF_RELEASES >= days.size * ON_PHASE) phase else days.first()
        }
    }
}
