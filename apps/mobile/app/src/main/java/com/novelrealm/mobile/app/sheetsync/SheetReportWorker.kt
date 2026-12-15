package com.novelrealm.mobile.app.sheetsync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.novelrealm.mobile.core.data.sheetreport.PendingSheetStore
import com.novelrealm.mobile.core.data.sheetreport.SheetReportRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val WORK_NAME = "sheet-reports"

/**
 * Sends the reports of the sheets the server did not take, once the network is back, and again until they are through,
 * as the progress of the reader: after too many reports within the hour, the backoff of the work spaces the attempts.
 */
class SheetReportWorker(
    context: Context,
    parameters: WorkerParameters,
    private val reports: SheetReportRepository,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = if (reports.sendPending()) Result.success() else Result.retry()

    /** Builds the worker with the reports of the container, and schedules it whenever a sheet waits. */
    class Sync(private val context: Context, private val reports: SheetReportRepository,
        private val pending: PendingSheetStore) : WorkerFactory() {

        override fun createWorker(appContext: Context, workerClassName: String,
            workerParameters: WorkerParameters): ListenableWorker? =

            if (workerClassName == SheetReportWorker::class.java.name) {
                SheetReportWorker(appContext, workerParameters, reports)
            } else {
                null
            }

        fun start(scope: CoroutineScope) {
            scope.launch {
                pending.waiting.collect { waiting -> if (waiting) schedule() }
            }
        }

        private fun schedule() {
            val request = OneTimeWorkRequestBuilder<SheetReportWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
