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
 * app/src/main/java/eu/kanade/tachiyomi/data/library/LibraryUpdateNotifier.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.app.libraryupdate

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.ForegroundInfo
import com.novelrealm.mobile.R
import com.novelrealm.mobile.app.notify.display.LOCAL_NOTIFICATION_ID
import com.novelrealm.mobile.app.notify.display.PushChannel
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.app.notify.display.createPushChannels
import com.novelrealm.mobile.app.notify.display.openAppIntent
import com.novelrealm.mobile.core.data.library.refresh.FoundChapter
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateQueue
import com.novelrealm.mobile.core.data.library.refresh.UpdateFailure
import com.novelrealm.mobile.core.data.library.refresh.UpdatedNovel
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import java.math.RoundingMode
import java.text.NumberFormat

private const val PROGRESS_CHANNEL = "library_update_progress"
private const val ERROR_CHANNEL = "library_update_errors"
private const val NEW_CHAPTERS_GROUP = "com.novelrealm.mobile.library_update"
private const val PROGRESS_ID = -101
private const val ERROR_ID = -102
private const val SIZE_WARNING_ID = -103
private const val NEW_CHAPTERS_ID = -301
private const val NOVEL_TAG_PREFIX = "library-update:"
private const val PROGRESS_INTERVAL_MS = 500L
private const val WARNING_TIMEOUT_MS = 30_000L
private const val TITLE_LENGTH = 45
private const val UPDATING_TITLE_LENGTH = 40
private const val FILES_AUTHORITY_SUFFIX = ".updates"

/** Mihon's warning: more novels than this of one source in one update weigh on the site. */
internal const val NOVELS_PER_SOURCE_WARNING = 60

/** Mihon offers to download the new chapters of a notification up to this many. */
internal const val CHAPTERS_TO_DOWNLOAD = 15

/** Mihon names at most this many chapters in a notification, then counts the others. */
internal const val NAMED_CHAPTERS = 5

/**
 * The notifications of the update of the library, as Mihon's: its progress, with Cancel; the warning of a large update;
 * the failures, which open a file of them by error and by source; and the new chapters, a summary then one notification
 * per novel, which opens its first new chapter, with Mark as read, View chapters and Download.
 */
class LibraryUpdateNotifier(context: Context) {

    private val appContext: Context = context
    private val manager = NotificationManagerCompat.from(appContext)
    private var lastProgress = 0L
    private val percent = NumberFormat.getPercentInstance().apply {
        roundingMode = RoundingMode.DOWN
        maximumFractionDigits = 0
    }

    init {
        createPushChannels(appContext)
        manager.createNotificationChannelsCompat(listOf(
            NotificationChannelCompat.Builder(PROGRESS_CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(appContext.getString(R.string.notification_library_progress_channel_title)).build(),
            NotificationChannelCompat.Builder(ERROR_CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(appContext.getString(R.string.notification_library_errors_channel_title)).build(),
        ))
    }

    fun foregroundInfo(): ForegroundInfo {
        val notification = progressOf(emptyList(), 0, 0)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(PROGRESS_ID, notification)
        }
    }

    // Called from the five sources at once: an update faster than the shade shows it is skipped.
    @Synchronized
    fun showProgress(updating: List<String>, done: Int, total: Int) {
        val now = SystemClock.elapsedRealtime()

        if (done < total && now - lastProgress < PROGRESS_INTERVAL_MS) return

        lastProgress = now
        post(PROGRESS_ID, progressOf(updating, done, total))
    }

    fun cancelProgress() = manager.cancel(PROGRESS_ID)

    fun showSizeWarning(queue: LibraryUpdateQueue) {
        val largest = queue.queued.groupingBy { it.edition.source }.eachCount().values.maxOrNull() ?: 0

        if (largest <= NOVELS_PER_SOURCE_WARNING) return

        val text = appContext.getString(R.string.notification_library_size_warning_message)

        post(SIZE_WARNING_ID, NotificationCompat.Builder(appContext, PROGRESS_CHANNEL)
            .setContentTitle(appContext.getString(R.string.notification_library_warning_title))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setTimeoutAfter(WARNING_TIMEOUT_MS)
            .build())
    }

    /** The novels the update could not check, in a file the notification opens. */
    fun showErrors(failures: List<UpdateFailure>) {
        if (failures.isEmpty()) return

        val failed = failures.size
        val uri = FileProvider.getUriForFile(appContext, appContext.packageName + FILES_AUTHORITY_SUFFIX,
            writeErrorFile(appContext, failures))
        val open = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "text/plain")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)

        post(ERROR_ID, NotificationCompat.Builder(appContext, ERROR_CHANNEL)
            .setContentTitle(appContext.resources.getQuantityString(R.plurals.notification_library_update_error_title,
                failed, failed))
            .setContentText(appContext.getString(R.string.notification_library_show_errors_message))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(PendingIntent.getActivity(appContext, ERROR_ID, open, PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build())
    }

    /** A summary of the novels with new chapters, then one notification per novel. */
    fun showUpdates(novels: List<UpdatedNovel>) {
        if (novels.isEmpty()) return

        post(NEW_CHAPTERS_ID, summaryOf(novels))
        novels.forEach { novel -> post(NEW_CHAPTERS_ID, novelOf(novel), tag = "$NOVEL_TAG_PREFIX${novel.novelId}") }
    }

    /** The notification of [novelId] once its chapters are marked read, as Mihon's button does. */
    fun dismiss(novelId: Long) = manager.cancel("$NOVEL_TAG_PREFIX$novelId", NEW_CHAPTERS_ID)

    private fun progressOf(updating: List<String>, done: Int, total: Int): Notification {
        val share = if (total == 0) 0f else done.toFloat() / total

        return NotificationCompat.Builder(appContext, PROGRESS_CHANNEL)
            .setContentTitle(appContext.getString(R.string.notification_library_updating_title, percent.format(share)))
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText(updating.joinToString("\n") { it.chop(UPDATING_TITLE_LENGTH) }))
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setProgress(total, done, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .addAction(0, appContext.getString(R.string.common_cancel),
                LibraryUpdateActionReceiver.cancel(appContext))
            .build()
    }

    private fun summaryOf(novels: List<UpdatedNovel>): Notification {
        val single = novels.singleOrNull()

        return chaptersBuilder(appContext)
            .setContentTitle(appContext.getString(R.string.notification_library_new_chapters_title))
            .setContentText(single?.title?.chop(TITLE_LENGTH) ?: appContext.resources.getQuantityString(
                R.plurals.notification_library_new_chapters_summary, novels.size, novels.size))
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText(novels.joinToString("\n") { it.title.chop(TITLE_LENGTH) }))
            .setGroupSummary(true)
            .setContentIntent(openAppIntent(appContext, null, NEW_CHAPTERS_ID))
            .build()
    }

    private fun novelOf(novel: UpdatedNovel): Notification {
        val description = chaptersDescription(novel.chapters).resolve(appContext)
        val ids = novel.chapters.map { it.id }
        val first = PushTarget(LOCAL_NOTIFICATION_ID, novel.novelId, ids.firstOrNull())
        val builder = chaptersBuilder(appContext)
            .setContentTitle(novel.title)
            .setContentText(description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(description))
            .setContentIntent(openAppIntent(appContext, first, requestOf(novel.novelId, "open")))
            .addAction(0, appContext.getString(R.string.notification_library_mark_read_label),
                LibraryUpdateActionReceiver.markRead(appContext, novel.novelId, ids))
            .addAction(0, appContext.getString(R.string.notification_library_view_chapters_label), openAppIntent(
                appContext, PushTarget(LOCAL_NOTIFICATION_ID, novel.novelId), requestOf(novel.novelId, "view")))

        if (ids.size <= CHAPTERS_TO_DOWNLOAD) {
            builder.addAction(0, appContext.getString(R.string.notification_library_download_label),
                LibraryUpdateActionReceiver.download(appContext, novel.novelId, ids))
        }

        return builder.build()
    }

    private fun post(id: Int, notification: Notification, tag: String? = null) {
        val refused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

        if (!refused) manager.notify(tag, id, notification)
    }
}

// The new chapters ring as those of the push do, in a group of their own, without their names on a locked screen.
private fun chaptersBuilder(context: Context) = NotificationCompat.Builder(context, PushChannel.CHAPTERS.id)
    .setSmallIcon(R.drawable.ic_notification)
    .setGroup(NEW_CHAPTERS_GROUP)
    .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
    .setPriority(NotificationCompat.PRIORITY_HIGH)
    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
    .setPublicVersion(NotificationCompat.Builder(context, PushChannel.CHAPTERS.id)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(context.getString(R.string.app_name))
        .setContentText(context.getString(R.string.notification_library_new_chapters_title))
        .build())
    .setAutoCancel(true)

/**
 * Mihon's words for the new chapters of a novel: their numbers, the first [NAMED_CHAPTERS] then a count of the others,
 * or a count alone when none has a number.
 */
internal fun chaptersDescription(chapters: List<FoundChapter>): UiText {
    val numbers = chapters.sortedBy { it.number }.map { it.label() }.distinct()
    val others = chapters.size - numbers.size
    val unnamed = numbers.size - NAMED_CHAPTERS

    return when {
        numbers.isEmpty() -> UiText.Plural(R.plurals.notification_library_chapters_generic_message, chapters.size)
        numbers.size == 1 && others == 0 ->
            UiText.Resource(R.string.notification_library_chapter_single_message, numbers)
        numbers.size == 1 ->
            UiText.Resource(R.string.notification_library_chapter_single_and_more_message, numbers + others)
        unnamed > 0 -> UiText.Plural(R.plurals.notification_library_chapters_multiple_and_more_message, unnamed,
            listOf(numbers.take(NAMED_CHAPTERS).joinToString(", "), unnamed))
        else -> UiText.Resource(R.string.notification_library_chapters_multiple_message, listOf(numbers.joinToString()))
    }
}

// The number the site gives the chapter, such as 12.5, else the number of the server.
private fun FoundChapter.label(): String = sourceNumber?.stripTrailingZeros()?.toPlainString() ?: number.toString()

private fun requestOf(novelId: Long, action: String): Int = "$NOVEL_TAG_PREFIX$novelId:$action".hashCode()

private fun String.chop(length: Int): String = if (this.length <= length) this else take(length - 1) + "…"
