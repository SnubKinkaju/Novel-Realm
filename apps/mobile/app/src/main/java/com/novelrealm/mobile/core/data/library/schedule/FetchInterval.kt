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
 * domain/src/main/java/tachiyomi/domain/manga/interactor/FetchInterval.kt
 * Modified for Novel Realm: manga renamed novel; java.time rather than kotlinx-datetime; the day of the check and its
 * window in one FetchDay; the arithmetic of the next check apart from the novel, as FetchPlan, so that a test gives it
 * release days alone.
 */
package com.novelrealm.mobile.core.data.library.schedule

import com.novelrealm.mobile.core.data.chapterlookup.GetChaptersByNovelId
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.time.Instant as KotlinInstant

/** The next day an update of the library checks a novel, and its days between releases; null before any check. */
data class FetchPlan(val nextUpdate: Instant? = null, val interval: Int = 0)

/**
 * The day an update of the library runs, in the zone of the device, and the [window] of days around it that count as
 * now: by default the day before and the day after.
 */
data class FetchDay(
    val today: LocalDate,
    val zone: ZoneId,
    val window: ClosedRange<Instant> = FetchInterval.window(today, zone),
) {
    fun startOf(day: LocalDate): Instant = day.atStartOfDay(zone).toInstant()

    fun dayOf(instant: KotlinInstant): LocalDate =
        Instant.ofEpochMilli(instant.toEpochMilliseconds()).atZone(zone).toLocalDate()

    companion object {
        fun now(zone: ZoneId = ZoneId.systemDefault()): FetchDay = FetchDay(LocalDate.now(zone), zone)
    }
}

/**
 * Works out a novel's fetch interval and the next day to check it for new chapters: estimated from the days its
 * chapters came, or every N days when the member set the interval by hand (stored negative, as Mihon does).
 */
class FetchInterval(private val getChaptersByNovelId: GetChaptersByNovelId) {

    /** @param foundRelease whether the check that led here found new chapters. */
    suspend fun withFetchInterval(novel: Novel, day: FetchDay = FetchDay.now(), foundRelease: Boolean = false):
        NovelUpdate {
        val manual = novel.fetchInterval < 0
        val schedule = if (manual) {
            // The check that found a release is the novel's last update
            val lastUpdate = if (foundRelease) day.today else novel.lastUpdate?.let(day::dayOf)

            ReleaseSchedule.fixed(-novel.fetchInterval, lastUpdate ?: day.today)
        } else {
            ReleaseSchedule.estimate(ReleaseHistory.of(getChaptersByNovelId.await(novel.id), day.zone), day.today)
        }

        val expected = novel.nextUpdate?.let { Instant.ofEpochMilli(it.toEpochMilliseconds()) }
        val plan = next(schedule, FetchPlan(expected), day, foundRelease)

        return NovelUpdate(novel.id) {
            nextUpdate = plan.nextUpdate?.let { KotlinInstant.fromEpochMilliseconds(it.toEpochMilli()) }
            fetchInterval = if (manual) novel.fetchInterval else schedule.interval
        }
    }

    companion object {
        const val MAX_INTERVAL = 28

        private const val GRACE_PERIOD = 1L

        /** The next check of a novel whose plan was [state] and whose releases are [history]. */
        fun plan(state: FetchPlan, history: ReleaseHistory, day: FetchDay, foundRelease: Boolean = false): FetchPlan =
            next(ReleaseSchedule.estimate(history, day.today), state, day, foundRelease)

        fun window(today: LocalDate, zone: ZoneId): ClosedRange<Instant> {
            val start = today.atStartOfDay(zone).toInstant()

            return start.minus(GRACE_PERIOD, ChronoUnit.DAYS)..start.plus(GRACE_PERIOD, ChronoUnit.DAYS)
        }

        private fun next(schedule: ReleaseSchedule, state: FetchPlan, day: FetchDay, foundRelease: Boolean): FetchPlan {
            val today = day.today
            val expected = state.nextUpdate
            val expectedDay = expected?.atZone(day.zone)?.toLocalDate()
            // A release on or after the expected day means the next one is counted from it instead
            val isAwaitingRelease = expected != null && expectedDay != null &&
                expected in day.window.start..day.window.endInclusive.plusMillis(1) &&
                (schedule.lastRelease == null || schedule.lastRelease < expectedDay)
            val nextUpdate = when {
                foundRelease -> day.startOf(schedule.nextCheckAfterRelease(today))
                isAwaitingRelease -> expected
                else -> day.startOf(schedule.nextCheck(today))
            }

            return FetchPlan(nextUpdate, schedule.interval)
        }
    }
}
