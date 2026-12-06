package com.novelrealm.mobile.app.offline

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.novelrealm.mobile.core.data.reading.ProgressRepository

private const val WORK_NAME = "progress-sync"

/** Sends the reading progress made without a network once the network is back, and again until it is through. */
class ProgressSyncWorker(
    context: Context,
    parameters: WorkerParameters,
    private val progress: ProgressRepository,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = if (progress.sendPending()) Result.success() else Result.retry()

    companion object {
        fun schedule(context: Context) {
            val request = OneTimeWorkRequestBuilder<ProgressSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
