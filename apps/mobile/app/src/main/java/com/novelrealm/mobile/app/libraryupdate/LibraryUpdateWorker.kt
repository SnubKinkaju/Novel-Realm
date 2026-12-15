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
 */package com.novelrealm.mobile.app.libraryupdate

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.refresh.LibraryRefreshRepository
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateOutcome
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateQueue
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateRequestStore
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateResult
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateScope
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettingsStore
import com.novelrealm.mobile.core.data.library.refresh.UpdateError
import com.novelrealm.mobile.core.data.library.refresh.UpdateFailure
import com.novelrealm.mobile.core.data.library.refresh.UpdateProgress
import com.novelrealm.mobile.core.data.library.refresh.UpdatedNovel
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.siteerror.siteErrorText
import java.io.File

private const val ERROR_FILE = "library_update/novelrealm_update_errors.txt"

/** What the worker reads and tells; [onUpdated] hears the novels it told of, whose chapters may download. */
class LibraryUpdateWorkerDeps(
    val refresh: LibraryRefreshRepository,
    val requests: LibraryUpdateRequestStore,
    val settings: LibraryUpdateSettingsStore,
    val notifier: LibraryUpdateNotifier,
    val scheduler: LibraryUpdateScheduler,
    val onUpdated: (List<UpdatedNovel>) -> Unit,
)

/**
 * Runs an update of the library in WorkManager, as Mihon's LibraryUpdateJob: the scheduled one waits while one the
 * member asked runs, and each shows its progress in a notification it can be cancelled from, then the new chapters and
 * the failures.
 */
class LibraryUpdateWorker(
    context: Context,
    parameters: WorkerParameters,
    private val deps: LibraryUpdateWorkerDeps,
) : CoroutineWorker(context, parameters) {

    private val progress = object : UpdateProgress {
        override fun onQueued(queue: LibraryUpdateQueue) = deps.notifier.showSizeWarning(queue)

        override fun onProgress(updating: List<String>, done: Int, total: Int) =
            deps.notifier.showProgress(updating, done, total)
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = deps.notifier.foregroundInfo()

    override suspend fun doWork(): Result {
        val scheduled = WORK_NAME_AUTO in tags

        if (scheduled && deps.scheduler.deferred(deps.settings.settings.value)) return Result.retry()

        // Android refuses a foreground service to an app in the background: the update then runs without one.
        try {
            setForeground(getForegroundInfo())
        } catch (_: IllegalStateException) {
            Unit
        }

        val scope = LibraryUpdateScope.of(inputData.getLong(KEY_SCOPE, LibraryUpdateScope.Library.key))

        deps.requests.started(scope)

        return try {
            resultOf(deps.refresh.update(scope, progress), scheduled)
        } finally {
            deps.notifier.cancelProgress()
            deps.requests.finished()
        }
    }

    // A server out of reach leaves the whole library unread: the scheduled update tries again a little later.
    private fun resultOf(outcome: LibraryUpdateOutcome, scheduled: Boolean): Result = when (outcome) {
        is LibraryUpdateOutcome.Done -> {
            finish(outcome.result)
            Result.success()
        }
        is LibraryUpdateOutcome.Failed -> if (scheduled) Result.retry() else Result.success()
        LibraryUpdateOutcome.SignedOut -> Result.success()
    }

    private fun finish(result: LibraryUpdateResult) {
        val told = toldOf(result.updated, deps.settings.settings.value.automatic)

        deps.notifier.showUpdates(told)
        deps.onUpdated(told)
        deps.notifier.showErrors(result.failures)
    }
}

/**
 * The novels whose new chapters the update tells of. The server pushes a member who updates automatically the chapters
 * other members find, and never those this device reported: then only these are told, else all of them.
 */
internal fun toldOf(updated: List<UpdatedNovel>, automatic: Boolean): List<UpdatedNovel> =
    if (automatic) updated.filter { it.foundHere } else updated

/** Writes Mihon's file of the failures in the cache of the app, where the notification of the failures opens it. */
internal fun writeErrorFile(context: Context, failures: List<UpdateFailure>): File {
    val file = File(context.cacheDir, ERROR_FILE).apply { parentFile?.mkdirs() }
    val title = context.getString(R.string.notification_library_errors_file_title)

    file.writeText(errorFileText(title, failures) { errorLabel(it).resolve(context) })

    return file
}

/** What the file of the failures says of [error]. */
internal fun errorLabel(error: UpdateError): UiText = when (error) {
    UpdateError.SourceNotFound -> UiText.Resource(R.string.notification_library_source_not_found_error)
    UpdateError.NoChapters -> UiText.Resource(R.string.notification_library_no_chapters_error)
    UpdateError.NotReported -> UiText.Resource(R.string.notification_library_not_reported_error)
    is UpdateError.Site -> siteErrorText(error.cause)
}

/** Mihon's file of the failures: [title], then each error, the sources it happened on, and their novels. */
internal fun errorFileText(title: String, failures: List<UpdateFailure>, label: (UpdateError) -> String): String =
    buildString {
        append(title).append("\n\n")
        failures.groupBy { label(it.error) }.forEach { (error, novels) ->
            append("\n! ").append(error).append('\n')
            novels.groupBy { it.source }.forEach { (source, inSource) ->
                append("  # ").append(source).append('\n')
                inSource.forEach { append("    - ").append(it.title).append('\n') }
            }
        }
    }
