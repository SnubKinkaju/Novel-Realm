// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/library/LibraryUpdateWorker.kt.
// Modified for Novel Realm: the companion's setupTask, startNow and stop as a class over the app's WorkManager; a
// manual run names the profile it was asked in.
package com.novelrealm.mobile.core.data.libraryupdate.work

import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import androidx.work.workDataOf
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

internal const val TAG = "LibraryUpdate"
internal const val WORK_NAME_AUTO = "LibraryUpdate-auto"
internal const val WORK_NAME_MANUAL = "LibraryUpdate-manual"
internal const val KEY_CATEGORY = "category"
internal const val KEY_PROFILE = "profile"
private const val FLEX_MINUTES = 10L
private const val BACKOFF_MINUTES = 10L

/**
 * Mihon's constraints of the scheduled update: a network, Wi-Fi or unmetered when the settings say, through a VPN as
 * well; the charger when they say; and a battery not low.
 */
internal fun constraintsOf(restrictions: Set<String>): Constraints {
    val unmetered = LibraryPreferences.DEVICE_NETWORK_NOT_METERED in restrictions
    val network = NetworkRequest.Builder().apply {
        removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)

        if (LibraryPreferences.DEVICE_ONLY_ON_WIFI in restrictions) {
            addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        }

        if (unmetered) addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }.build()

    // The request of a network applies from Android 9; the type of network stands in for it before.
    return Constraints.Builder()
        .setRequiredNetworkRequest(network, if (unmetered) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .setRequiresCharging(LibraryPreferences.DEVICE_CHARGING in restrictions)
        .setRequiresBatteryNotLow(true)
        .build()
}

/** The library update in WorkManager, as Mihon's `setupTask`, `startNow` and `stop`. */
class LibraryUpdateScheduler(private val workManager: WorkManager, private val preferences: LibraryPreferences) {

    /** Schedules the update every interval the settings set, or cancels it when the automatic update is off. */
    fun setupTask(interval: Int = preferences.autoUpdateInterval.get()) {
        if (interval <= 0) {
            workManager.cancelUniqueWork(WORK_NAME_AUTO)

            return
        }

        val request = PeriodicWorkRequestBuilder<LibraryUpdateWorker>(interval.toLong(), TimeUnit.HOURS, FLEX_MINUTES,
            TimeUnit.MINUTES)
            .addTag(TAG)
            .addTag(WORK_NAME_AUTO)
            .setConstraints(constraintsOf(preferences.autoUpdateDeviceRestrictions.get()))
            .setBackoffCriteria(BackoffPolicy.LINEAR, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(WORK_NAME_AUTO, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Starts an update of [categoryId], or of the library, in [profile] now; false when one already runs. */
    suspend fun startNow(profile: String, categoryId: Long? = null): Boolean {
        if (isRunning(TAG)) return false

        val input = workDataOf(KEY_CATEGORY to (categoryId ?: -1L), KEY_PROFILE to profile)
        val request = OneTimeWorkRequestBuilder<LibraryUpdateWorker>()
            .addTag(TAG)
            .addTag(WORK_NAME_MANUAL)
            .setInputData(input)
            .build()

        workManager.enqueueUniqueWork(WORK_NAME_MANUAL, ExistingWorkPolicy.KEEP, request)

        return true
    }

    /** Stops the update running; a scheduled one is scheduled again for its next turn, as in Mihon. */
    suspend fun stop() {
        val running = WorkQuery.Builder.fromTags(listOf(TAG)).addStates(listOf(WorkInfo.State.RUNNING)).build()

        workManager.getWorkInfosFlow(running).first().forEach { work ->
            workManager.cancelWorkById(work.id)

            if (WORK_NAME_AUTO in work.tags) setupTask()
        }
    }

    /** Whether a manual update runs, which a scheduled one waits for. */
    suspend fun manualRunning(): Boolean = isRunning(WORK_NAME_MANUAL)

    private suspend fun isRunning(tag: String): Boolean =
        workManager.getWorkInfosByTagFlow(tag).first().any { it.state == WorkInfo.State.RUNNING }
}
