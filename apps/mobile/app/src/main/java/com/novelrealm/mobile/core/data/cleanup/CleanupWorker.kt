package com.novelrealm.mobile.core.data.cleanup

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import kotlin.time.Clock

private const val CLEANUP_WORK = "DatabaseCleanup"

/**
 * The clean-up of the open profile's database, at most once a day, started with the app while the phone is idle
 * enough: the battery not low.
 */
class CleanupWorker private constructor(
    context: Context,
    parameters: WorkerParameters,
    private val repository: CleanupRepository,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val now = Clock.System.now()

        if (!repository.isDue(now)) return Result.success()

        val report = repository.run(now)

        Log.i(CLEANUP_WORK, "removed $report")

        return Result.success()
    }

    class Factory(private val repository: () -> CleanupRepository) : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String,
            workerParameters: WorkerParameters): ListenableWorker? =

            if (workerClassName == CleanupWorker::class.java.name) {
                CleanupWorker(appContext, workerParameters, repository())
            } else {
                null
            }
    }

    companion object {
        /** Asks for a clean-up; the worker does nothing when the last one is less than a day old. */
        fun enqueue(workManager: WorkManager) {
            val request = OneTimeWorkRequestBuilder<CleanupWorker>()
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()

            workManager.enqueueUniqueWork(CLEANUP_WORK, ExistingWorkPolicy.KEEP, request)
        }
    }
}
