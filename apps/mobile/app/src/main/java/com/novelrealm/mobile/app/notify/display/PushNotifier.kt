package com.novelrealm.mobile.app.notify.display

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.resolve

private const val SUMMARY_TAG_PREFIX = "summary:"
private const val OPEN_FLAGS =
    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP

// Notifications are told apart by their tag, the id of the server, which a Long would overflow as the Int id.
private const val NOTIFICATION_ID = 0

/**
 * Shows the notifications in the shade, each under the id of the server: a push and the catch-up that bring the same
 * notification replace it rather than doubling it, and only the first rings. They group per channel under a summary,
 * and a secure lock screen shows their public version, without names.
 */
class PushNotifier(context: Context) {

    private val appContext: Context = context
    private val manager: NotificationManagerCompat = NotificationManagerCompat.from(appContext)

    @Synchronized
    fun show(message: PushMessage) {
        val refused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

        if (refused) return

        val channel = channelOf(message.type)

        manager.notify(message.target.notificationId.toString(), NOTIFICATION_ID, notificationOf(message, channel))
        manager.notify("$SUMMARY_TAG_PREFIX${channel.id}", NOTIFICATION_ID, summaryOf(channel))
    }

    /** On the end of the session: what the shade still shows belongs to the account that left. */
    fun clearAll() {
        manager.cancelAll()
    }

    fun postedIds(): List<Long> = manager.activeNotifications.mapNotNull { it.tag?.toLongOrNull() }

    @Synchronized
    fun dismissRead(ids: Set<Long>) {
        val active = manager.activeNotifications
        val remainingGroups = active.filter { entry ->
            entry.tag?.toLongOrNull()?.let { it !in ids } == true
        }.map { it.notification.group }.toSet()

        ids.forEach { manager.cancel(it.toString(), NOTIFICATION_ID) }
        active.filter { it.tag?.startsWith(SUMMARY_TAG_PREFIX) == true && it.notification.group !in remainingGroups }
            .forEach { manager.cancel(it.tag, it.id) }
    }

    private fun notificationOf(message: PushMessage, channel: PushChannel): Notification {
        val text = pushTextOf(message)

        return baseOf(channel)
            .setContentTitle(text.title.resolve(appContext))
            .setContentText(text.body?.resolve(appContext))
            .setContentIntent(openIntent(message.target))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersionOf(channel))
            .build()
    }

    private fun summaryOf(channel: PushChannel): Notification = baseOf(channel)
        .setContentTitle(appContext.getString(channel.title))
        .setGroupSummary(true)
        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
        .setContentIntent(openIntent(target = null))
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setPublicVersion(publicVersionOf(channel))
        .build()

    private fun publicVersionOf(channel: PushChannel): Notification = NotificationCompat.Builder(appContext, channel.id)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(appContext.getString(R.string.app_name))
        .setContentText(appContext.getString(channel.publicText))
        .build()

    private fun baseOf(channel: PushChannel): NotificationCompat.Builder =
        NotificationCompat.Builder(appContext, channel.id)
            .setSmallIcon(R.drawable.ic_notification)
            .setGroup(channel.group)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)

    /**
     * Opens the activity of the app, which the manifest launches singleTop: a running app receives the target in
     * `onNewIntent`. The intent names no launcher action, which Android would match to the running task and only bring
     * forward, dropping the target. One request code per notification keeps their intents apart.
     */
    private fun openIntent(target: PushTarget?): PendingIntent? {
        val component = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)?.component
            ?: return null

        val intent = Intent().setComponent(component).addFlags(OPEN_FLAGS)

        target?.writeTo(intent)

        return PendingIntent.getActivity(
            appContext,
            target?.notificationId?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
