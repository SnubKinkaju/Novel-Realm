// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.offline

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.novelrealm.mobile.core.data.download.DownloadRepository
import com.novelrealm.mobile.core.data.download.DownloadRun
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.core.data.download.DownloadWait
import com.novelrealm.mobile.core.data.download.failedSince
import com.novelrealm.mobile.core.data.download.waitsUntil
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

private const val WORK_NAME = "chapter-downloads"
private const val RETRY_DELAY_SECONDS = 30L

/** What the worker reads and tells: the queue, its settings, the network, and the notifications. */
class DownloadWorkerDeps(
    val downloads: DownloadRepository,
    val settings: DownloadSettingsStore,
    val network: DownloadNetwork,
    val notifier: DownloadNotifier,
)

/**
 * Runs the queue of downloads in WorkManager, as Mihon's DownloadWorker: it checks the network itself, so that a queue
 * held back by it says why in the queue and in a notification instead of waiting in silence, then shows the progress
 * and each chapter it gives up on in a notification and outlives the app. A queue that waits comes back by itself once
 * the network fits, or once the pause its sites asked for is over.
 */
class DownloadWorker(
    context: Context,
    parameters: WorkerParameters,
    private val deps: DownloadWorkerDeps,
) : CoroutineWorker(context, parameters) {

    override suspend fun getForegroundInfo(): ForegroundInfo = deps.notifier.foregroundInfo(deps.downloads.queue.value)

    override suspend fun doWork(): Result = coroutineScope {
        val downloads = deps.downloads
        val issue = { deps.network.issue(deps.settings.settings.value.wifiOnly) }

        downloads.hold(issue())

        if (downloads.waiting.value != null) return@coroutineScope waitForNetwork()

        // Android refuses a foreground service to an app in the background: the queue then runs without one.
        try {
            setForeground(getForegroundInfo())
        } catch (_: IllegalStateException) {
            Unit
        }

        val progress = launch {
            var before = downloads.queue.value

            downloads.queue.collect { queue ->
                deps.notifier.showProgress(queue)
                queue.failedSince(before).forEach(deps.notifier::showChapterError)
                before = queue
            }
        }

        val run = downloads.run(issue)

        progress.cancel()

        when (run) {
            DownloadRun.WAITING -> return@coroutineScope waitForNetwork()
            DownloadRun.PAUSED -> deps.notifier.showPaused(downloads.queue.value)
            DownloadRun.HELD -> waitForSites()
            DownloadRun.DONE -> deps.notifier.dismissProgress()
        }

        Result.success()
    }

    // The sites left asked the app to pause: no worker waits through the pause, the queue runs again once it is over.
    private fun waitForSites() {
        val now = System.currentTimeMillis()
        val pause = deps.downloads.queue.value.waitsUntil(now)?.minus(now) ?: 0L

        deps.notifier.dismissProgress()
        startAfter(applicationContext, pause)
    }

    private fun waitForNetwork(): Result {
        val reason = deps.downloads.waiting.value ?: DownloadWait.NO_NETWORK

        deps.notifier.showWarning(reason)
        startWhenConnected(applicationContext, reason)

        return Result.success()
    }

    companion object {
        /** Runs the queue now; a run already going keeps reading the queue as it changes, unless [replace]. */
        fun start(context: Context, replace: Boolean = false) {
            val policy = if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP

            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy,
                OneTimeWorkRequestBuilder<DownloadWorker>().build())
        }

        /**
         * Runs the queue again once the network it waits for is back, after this run ends. The delay keeps a network
         * WorkManager accepts but the check of the worker refuses from running it in a loop.
         */
        private fun startWhenConnected(context: Context, reason: DownloadWait) {
            val network = if (reason == DownloadWait.NO_WIFI) NetworkType.UNMETERED else NetworkType.CONNECTED
            val request = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .setInitialDelay(RETRY_DELAY_SECONDS, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE,
                request)
        }

        /** Runs the queue again after [delayMillis], once this run ends, on any network: the run checks it. */
        private fun startAfter(context: Context, delayMillis: Long) {
            val request = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE,
                request)
        }
    }
}
