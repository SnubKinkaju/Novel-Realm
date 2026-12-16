// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/library/MetadataUpdateWorker.kt.
// Modified for Novel Realm: built by a factory of the app's WorkManager configuration; the per-source loop is the
// library update's, asked for the details alone; it stops once another profile opens.
package com.novelrealm.mobile.core.data.libraryupdate.work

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
import com.novelrealm.mobile.core.data.libraryupdate.run.LibraryUpdateRunner
import com.novelrealm.mobile.core.data.libraryupdate.run.RunnerInput
import com.novelrealm.mobile.core.data.libraryupdate.run.UpdateProgress
import com.novelrealm.mobile.core.data.libraryupdate.run.UpdateReport
import com.novelrealm.mobile.core.data.novel.LibraryNovel
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

private const val METADATA_TAG = "MetadataUpdate"

/**
 * What the metadata worker needs: the library, the per-source loop, and the notifications of the library update: its
 * progress, its warning of a large source, its foreground notification and its end.
 */
class MetadataUpdateParts(
    val library: suspend () -> List<LibraryNovel>,
    val runner: LibraryUpdateRunner,
    val progress: UpdateProgress,
    val warnSize: (Collection<Int>) -> Unit,
    val foreground: () -> ForegroundInfo,
    val finished: () -> Unit,
)

/** One refresh of the details and covers of the whole library, the chapters left alone; the report says what failed. */
suspend fun MetadataUpdateParts.refresh(): UpdateReport {
    val queue = library()

    warnSize(queue.groupingBy { it.novel.source }.eachCount().values)

    try {
        return runner.run(queue, RunnerInput(fetchDetails = true, progress, fetchChapters = false))
    } finally {
        finished()
    }
}

/**
 * Mihon's refresh of the details and covers of the whole library, from the settings: five sources at once, one novel
 * at a time per source, the failures ignored.
 */
class MetadataUpdateWorker private constructor(
    context: Context,
    parameters: WorkerParameters,
    private val parts: MetadataUpdateParts,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        runCatching { setForeground(getForegroundInfo()) }

        val outcome = runCatching { parts.refresh() }

        return when (outcome.exceptionOrNull()) {
            null, is CancellationException -> Result.success()
            else -> Result.failure()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = parts.foreground()

    class Factory(private val parts: () -> MetadataUpdateParts) : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String,
            workerParameters: WorkerParameters): ListenableWorker? =

            if (workerClassName == MetadataUpdateWorker::class.java.name) {
                MetadataUpdateWorker(appContext, workerParameters, parts())
            } else {
                null
            }
    }

    companion object {
        /** Starts the refresh now; false when one already runs. */
        suspend fun startNow(workManager: WorkManager): Boolean {
            val running = workManager.getWorkInfosByTagFlow(METADATA_TAG).first()

            if (running.any { it.state == WorkInfo.State.RUNNING }) return false

            val request = OneTimeWorkRequestBuilder<MetadataUpdateWorker>().addTag(METADATA_TAG).build()

            workManager.enqueueUniqueWork(METADATA_TAG, ExistingWorkPolicy.KEEP, request)

            return true
        }
    }
}
