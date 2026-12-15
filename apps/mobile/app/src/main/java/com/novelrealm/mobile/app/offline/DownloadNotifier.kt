// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.offline

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import com.novelrealm.mobile.R
import com.novelrealm.mobile.app.notify.display.LOCAL_NOTIFICATION_ID
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.app.notify.display.openAppIntent
import com.novelrealm.mobile.core.data.chaptertext.SiteFailure
import com.novelrealm.mobile.core.data.download.ChapterDownload
import com.novelrealm.mobile.core.data.download.DownloadQueue
import com.novelrealm.mobile.core.data.download.DownloadWait

private const val PROGRESS_CHANNEL = "downloader_progress"
private const val WARNING_CHANNEL = "downloader_error"
private const val PROGRESS_ID = -201
private const val PAUSED_ID = -202
private const val WARNING_ID = -203
private const val CHAPTER_ERROR_ID = -204
private const val COMPLETE = 100
private const val TITLE_LENGTH = 15
private const val LINE_LENGTH = 30

/**
 * The notifications of the queue, as Mihon's DownloadNotifier: the progress of the chapter downloading, with Pause; the
 * queue paused, with Reprendre and Tout annuler; the warning of a queue the network holds back; and the chapter the
 * queue gave up on, with a button to its novel.
 */
class DownloadNotifier(context: Context) {

    private val appContext: Context = context
    private val manager = NotificationManagerCompat.from(appContext)

    init {
        manager.createNotificationChannelsCompat(listOf(
            NotificationChannelCompat.Builder(PROGRESS_CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(appContext.getString(R.string.notification_downloads_channel_title)).build(),
            NotificationChannelCompat.Builder(WARNING_CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(appContext.getString(R.string.notification_download_errors_channel_title)).build(),
        ))
    }

    fun foregroundInfo(queue: DownloadQueue): ForegroundInfo {
        val notification = progressOf(queue)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(PROGRESS_ID, notification)
        }
    }

    fun showProgress(queue: DownloadQueue) {
        if (queue.running.isEmpty()) return

        manager.cancel(PAUSED_ID)
        manager.cancel(WARNING_ID)
        post(PROGRESS_ID, progressOf(queue))
    }

    fun showPaused(queue: DownloadQueue) {
        dismissProgress()

        if (queue.items.isEmpty()) return

        post(PAUSED_ID, builder(PROGRESS_CHANNEL)
            .setContentTitle(appContext.getString(R.string.notification_download_paused_title))
            .setContentText(appContext.getString(R.string.notification_download_paused_message))
            .setSmallIcon(android.R.drawable.ic_media_pause)
            .addAction(0, appContext.getString(R.string.notification_download_resume_label),
                DownloadActionReceiver.pending(appContext, DownloadActionReceiver.ACTION_RESUME))
            .addAction(0, appContext.getString(R.string.notification_download_cancel_all_label),
                DownloadActionReceiver.pending(appContext, DownloadActionReceiver.ACTION_CLEAR))
            .build())
    }

    fun showWarning(reason: DownloadWait) {
        val text = reason.message(appContext)

        dismissProgress()
        post(WARNING_ID, builder(WARNING_CHANNEL)
            .setContentTitle(appContext.getString(R.string.notification_download_title)).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setAutoCancel(true)
            .build())
    }

    fun dismissProgress() = manager.cancel(PROGRESS_ID)

    /** Mihon's error of a chapter: the novel and the chapter, why it failed, and Show novel. */
    fun showChapterError(item: ChapterDownload) {
        val text = appContext.getString(item.failureMessage())
        val novel = PushTarget(LOCAL_NOTIFICATION_ID, item.novelId)

        post(CHAPTER_ERROR_ID, builder(WARNING_CHANNEL)
            .setContentTitle("${item.novelTitle}: ${item.chapterName(appContext)}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setAutoCancel(true)
            .addAction(0, appContext.getString(R.string.notification_download_show_novel_label),
                openAppIntent(appContext, novel, "download-error:${item.novelId}".hashCode()))
            .build())
    }

    private fun progressOf(queue: DownloadQueue): Notification {
        val current = queue.running.firstOrNull()
        val progress = current?.progress ?: 0

        return builder(PROGRESS_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(current?.notificationTitle(appContext)
                ?: appContext.getString(R.string.notification_download_title))
            .setContentText(appContext.resources.getQuantityString(R.plurals.notification_download_progress_message,
                queue.items.size, queue.items.size))
            .setProgress(COMPLETE, progress, progress == 0)
            .setOngoing(true)
            .addAction(0, appContext.getString(R.string.notification_download_pause_label),
                DownloadActionReceiver.pending(appContext, DownloadActionReceiver.ACTION_PAUSE))
            .build()
    }

    private fun builder(channel: String) = NotificationCompat.Builder(appContext, channel)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setContentIntent(openApp())

    private fun openApp(): PendingIntent? {
        val intent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName) ?: return null

        return PendingIntent.getActivity(appContext, 0, intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun post(id: Int, notification: Notification) {
        val refused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

        if (!refused) manager.notify(id, notification)
    }
}

/** What the queue and the notification say of a wait, as Mihon's warnings. */
fun DownloadWait.message(context: Context): String = when (this) {
    DownloadWait.NO_NETWORK -> context.getString(R.string.notification_download_no_network_message)
    DownloadWait.NO_WIFI -> context.getString(R.string.notification_download_no_wifi_message)
}

/** Mihon's « Titre - chapitre », each part cut short so that the line fits. */
private fun ChapterDownload.notificationTitle(context: Context): String =
    "${novelTitle.chop(TITLE_LENGTH)} - ${chapterName(context)}".chop(LINE_LENGTH)

private fun ChapterDownload.chapterName(context: Context): String = chapterTitle.ifBlank {
    context.getString(R.string.notification_download_chapter_title, chapterNumber)
}

/** What the reader says of the failure the site gave, else Mihon's unexpected error. */
@StringRes
internal fun ChapterDownload.failureMessage(): Int = when (SiteFailure.entries.firstOrNull { it.code == failure }) {
    SiteFailure.LOCKED -> R.string.reader_site_locked_message
    SiteFailure.CHALLENGE -> R.string.reader_site_challenge_message
    SiteFailure.RATE_LIMITED -> R.string.reader_site_rate_limited_message
    SiteFailure.NOT_FOUND -> R.string.reader_site_not_found_message
    SiteFailure.IMAGES_ONLY -> R.string.reader_site_images_only_message
    SiteFailure.DOWN -> R.string.reader_site_down_message
    null -> R.string.notification_download_unknown_error_message
}

private fun String.chop(length: Int): String = if (this.length <= length) this else take(length - 1) + "…"
