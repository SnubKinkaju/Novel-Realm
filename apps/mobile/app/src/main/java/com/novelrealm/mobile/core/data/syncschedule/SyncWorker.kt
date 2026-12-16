package com.novelrealm.mobile.core.data.syncschedule

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters

/** A sync of one profile, which the scheduler drops when another profile is open. */
class SyncWorker(
    context: Context,
    parameters: WorkerParameters,
    private val scheduler: SyncScheduler,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        scheduler.runJob(inputData.getString(KEY_PROFILE), inputData.getInt(KEY_ATTEMPT, 0))

        return Result.success()
    }
}

/** The upload of the custom covers of one profile that the server does not hold yet. */
class CoverUploadWorker(
    context: Context,
    parameters: WorkerParameters,
    private val upload: suspend (profileName: String?) -> Boolean,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = if (upload(inputData.getString(KEY_PROFILE))) {
        Result.success()
    } else {
        Result.retry()
    }
}

/** Builds the workers of the sync with what they need; any other class falls to the next factory. */
class SyncWorkerFactory(
    private val scheduler: () -> SyncScheduler,
    private val upload: suspend (profileName: String?) -> Boolean,
) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        SyncWorker::class.java.name -> SyncWorker(appContext, workerParameters, scheduler())
        CoverUploadWorker::class.java.name -> CoverUploadWorker(appContext, workerParameters, upload)
        else -> null
    }
}
