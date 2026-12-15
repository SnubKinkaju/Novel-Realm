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
 * app/src/main/java/eu/kanade/tachiyomi/data/library/LibraryUpdateWorker.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.app.libraryupdate

import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import androidx.work.workDataOf
import com.novelrealm.mobile.app.offline.DownloadNetwork
import com.novelrealm.mobile.core.data.library.refresh.DeviceRestriction
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateScope
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettings
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

internal const val TAG = "LibraryUpdate"
internal const val WORK_NAME_AUTO = "LibraryUpdate-auto"
internal const val WORK_NAME_MANUAL = "LibraryUpdate-manual"
internal const val KEY_SCOPE = "category"
private const val FLEX_MINUTES = 10L
private const val BACKOFF_MINUTES = 10L

/**
 * The constraints of the scheduled update, as Mihon's: a network, Wi-Fi or unmetered when the settings say, through a
 * VPN as well; the charger when they say; and a battery not low.
 */
internal fun constraintsOf(restrictions: Set<DeviceRestriction>): Constraints {
    val unmetered = DeviceRestriction.NETWORK_NOT_METERED in restrictions
    val network = NetworkRequest.Builder().apply {
        removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)

        if (DeviceRestriction.ONLY_ON_WIFI in restrictions) addTransportType(NetworkCapabilities.TRANSPORT_WIFI)

        if (unmetered) addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }.build()

    // The request of a network applies from Android 9; the type of network stands in for it before.
    return Constraints.Builder()
        .setRequiredNetworkRequest(network, if (unmetered) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .setRequiresCharging(DeviceRestriction.CHARGING in restrictions)
        .setRequiresBatteryNotLow(true)
        .build()
}

/** The scheduled update of [settings], every interval they set; null when the automatic update is off. */
internal fun periodicRequestOf(settings: LibraryUpdateSettings): PeriodicWorkRequest? =
    settings.intervalHours.takeIf { it > 0 }?.let { hours ->
        PeriodicWorkRequestBuilder<LibraryUpdateWorker>(hours.toLong(), TimeUnit.HOURS, FLEX_MINUTES, TimeUnit.MINUTES)
            .addTag(TAG)
            .addTag(WORK_NAME_AUTO)
            .addTag(scheduleTagOf(settings))
            .setConstraints(constraintsOf(settings.deviceRestrictions))
            .setBackoffCriteria(BackoffPolicy.LINEAR, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()
    }

/** The tag that names the interval and the restrictions of a scheduled update, which WorkManager keeps with it. */
internal fun scheduleTagOf(settings: LibraryUpdateSettings): String {
    val restrictions = settings.deviceRestrictions.map { it.key }.sorted().joinToString(",")

    return "$WORK_NAME_AUTO:${settings.intervalHours}h:$restrictions"
}

/** Whether the automatic update WorkManager holds, [scheduled], is already the one [settings] ask for. */
internal fun isScheduledAsAsked(settings: LibraryUpdateSettings, scheduled: List<WorkInfo>): Boolean {
    val pending = scheduled.filterNot { it.state.isFinished }

    return if (settings.automatic) pending.any { scheduleTagOf(settings) in it.tags } else pending.isEmpty()
}

/** The update of [scope] the member asks for, which runs at once. */
internal fun manualRequestOf(scope: LibraryUpdateScope): OneTimeWorkRequest =
    OneTimeWorkRequestBuilder<LibraryUpdateWorker>()
        .addTag(TAG)
        .addTag(WORK_NAME_MANUAL)
        .setInputData(workDataOf(KEY_SCOPE to scope.key))
        .build()

/**
 * The update of the library in WorkManager, as Mihon's `setupTask`, `startNow` and `stop`. Before Android 9 the
 * constraints cannot ask for Wi-Fi, so [network] tells whether a scheduled update waits for it.
 */
class LibraryUpdateScheduler(private val workManager: WorkManager, private val network: DownloadNetwork) {

    /**
     * Schedules the update every interval of [settings], or cancels it when the automatic update is off. As Mihon sets
     * up its task only when the settings change, an update WorkManager already holds as asked is left as it is.
     */
    suspend fun schedule(settings: LibraryUpdateSettings) {
        if (!isScheduledAsAsked(settings, workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME_AUTO).first())) {
            setUp(settings)
        }
    }

    private fun setUp(settings: LibraryUpdateSettings) {
        val request = periodicRequestOf(settings)

        if (request == null) {
            workManager.cancelUniqueWork(WORK_NAME_AUTO)
        } else {
            workManager.enqueueUniquePeriodicWork(WORK_NAME_AUTO, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }

    /** Starts an update of [scope] now; false when an update, scheduled or asked, already runs. */
    suspend fun startNow(scope: LibraryUpdateScope): Boolean {
        if (isRunning(TAG)) return false

        workManager.enqueueUniqueWork(WORK_NAME_MANUAL, ExistingWorkPolicy.KEEP, manualRequestOf(scope))

        return true
    }

    /** Stops the update running; a scheduled one is scheduled again for its next turn, as in Mihon. */
    suspend fun stop(settings: LibraryUpdateSettings) {
        val running = WorkQuery.Builder.fromTags(listOf(TAG)).addStates(listOf(WorkInfo.State.RUNNING)).build()

        workManager.getWorkInfosFlow(running).first().forEach { work ->
            workManager.cancelWorkById(work.id)

            if (WORK_NAME_AUTO in work.tags) setUp(settings)
        }
    }

    /** Whether a scheduled update waits: for Wi-Fi before Android 9, or for the update the member asked to end. */
    suspend fun deferred(settings: LibraryUpdateSettings): Boolean {
        val wifiOnly = DeviceRestriction.ONLY_ON_WIFI in settings.deviceRestrictions
        val noWifi = Build.VERSION.SDK_INT < Build.VERSION_CODES.P && wifiOnly && network.issue(wifiOnly) != null

        return noWifi || isRunning(WORK_NAME_MANUAL)
    }

    private suspend fun isRunning(tag: String): Boolean =
        workManager.getWorkInfosByTagFlow(tag).first().any { it.state == WorkInfo.State.RUNNING }
}
