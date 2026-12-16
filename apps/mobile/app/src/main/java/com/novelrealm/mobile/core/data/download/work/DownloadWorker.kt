// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/download/DownloadWorker.kt.
// Modified for Novel Realm: built by a factory of the app's WorkManager configuration instead of injected; the work
// it starts and observes is the DownloadWorkControl the manager is given.
package com.novelrealm.mobile.core.data.download.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.novelrealm.mobile.core.data.download.manager.DownloadWorkControl
import com.novelrealm.mobile.core.data.download.queue.DownloadWarning
import com.novelrealm.mobile.core.data.download.queue.Downloader
import com.novelrealm.mobile.core.preference.settings.DownloadPreferences
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** What the worker runs: the downloader, the network it checks, the setting it checks it against, its notification. */
class DownloadWorkerParts(
    val downloader: Downloader,
    val network: DownloadNetwork,
    val preferences: DownloadPreferences,
    val notifier: DownloadNotifier,
)

/**
 * Owns the lifecycle of the downloader: starts it, and stops it when the system stops the worker or when no suitable
 * network is left.
 */
class DownloadWorker private constructor(
    context: Context,
    params: WorkerParameters,
    private val parts: DownloadWorkerParts,
) : CoroutineWorker(context, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo = parts.notifier.foregroundInfo()

    override suspend fun doWork(): Result {
        val networkIssue = parts.network.issue(parts.preferences.downloadOnlyOverWifi.get())

        if (networkIssue != null) {
            parts.downloader.stop(networkIssue)

            return Result.failure()
        }

        return if (parts.downloader.start()) {
            runDownloads()
            Result.success()
        } else {
            Result.failure()
        }
    }

    // Mihon's loop: the downloads run until the queue empties or the network no longer suits the settings
    private suspend fun runDownloads() {
        var networkIssue: DownloadWarning? = null

        try {
            setForegroundSafely()

            while (networkIssue == null && parts.downloader.isRunning) {
                delay(1.seconds)
                networkIssue = parts.network.issue(parts.preferences.downloadOnlyOverWifi.get())
            }
        } finally {
            // Stopped by WorkManager means already cancelled, and the downloader's lock would throw instead of stopping
            if (parts.downloader.isRunning && (networkIssue != null || isStopped)) {
                withContext(NonCancellable) { parts.downloader.stop(networkIssue) }
            }
        }
    }

    // Android refuses a foreground service started from the background on recent versions: the downloads go on, only
    // without the ongoing notification.
    private suspend fun setForegroundSafely() {
        try {
            setForeground(getForegroundInfo())
        } catch (_: IllegalStateException) {
            return
        }
    }

    /** Builds the download worker for the WorkManager configuration of the app. */
    class Factory(private val parts: () -> DownloadWorkerParts) : WorkerFactory() {
        override fun createWorker(
            appContext: Context,
            workerClassName: String,
            workerParameters: WorkerParameters,
        ): ListenableWorker? = if (workerClassName == DownloadWorker::class.java.name) {
            DownloadWorker(appContext, workerParameters, parts())
        } else {
            null
        }
    }

    /** The unique work of the downloads in WorkManager. */
    class Control(context: Context) : DownloadWorkControl {

        private val appContext = context.applicationContext

        override val isRunning: Flow<Boolean>
            get() = WorkManager.getInstance(appContext).getWorkInfosForUniqueWorkFlow(TAG)
                .map { list -> list.count { it.state == WorkInfo.State.RUNNING } == 1 }

        override fun start() {
            val request = OneTimeWorkRequestBuilder<DownloadWorker>().addTag(TAG).build()

            WorkManager.getInstance(appContext).enqueueUniqueWork(TAG, ExistingWorkPolicy.REPLACE, request)
        }
    }

    private companion object {
        const val TAG = "Downloader"
    }
}
