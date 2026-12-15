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
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.data.library.schedule

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** The next day an update of the library checks an edition, and its days between releases; null before any check. */
data class FetchPlan(val nextUpdate: Instant? = null, val interval: Int = 0)

/** The day an update of the library runs, in the zone of the device, and the days around it that count as now. */
data class FetchDay(val today: LocalDate, val zone: ZoneId) {
    val window: ClosedRange<Instant> = FetchInterval.window(today, zone)

    fun startOf(day: LocalDate): Instant = day.atStartOfDay(zone).toInstant()
}

/**
 * Works out the fetch interval of an edition and the next day to check it for new chapters, as Mihon's: the skip of
 * an edition outside its release period reads it. The intervals a member fixes by hand are left out.
 */
object FetchInterval {
    const val MAX_INTERVAL = 28

    private const val GRACE_PERIOD = 1L

    /**
     * The next check of an edition whose state was [state] and whose releases are [history].
     *
     * @param foundRelease whether the check that led here found new chapters.
     */
    fun withFetchInterval(state: FetchPlan, history: ReleaseHistory, day: FetchDay,
        foundRelease: Boolean = false): FetchPlan {
        val today = day.today
        val schedule = ReleaseSchedule.estimate(history, today)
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

    fun window(today: LocalDate, zone: ZoneId): ClosedRange<Instant> {
        val start = today.atStartOfDay(zone).toInstant()

        return start.minus(GRACE_PERIOD, ChronoUnit.DAYS)..start.plus(GRACE_PERIOD, ChronoUnit.DAYS)
    }
}
