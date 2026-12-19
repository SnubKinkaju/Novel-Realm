package com.novelrealm.mobile.app.notify.direct

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.novelrealm.mobile.R
import com.novelrealm.mobile.app.notify.display.PushChannel
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.app.notify.display.writeTo
import com.novelrealm.mobile.core.designsystem.text.resolve

private const val MESSAGE_ID = "direct-message-id"
private const val CHILD_ID = 0
private const val OPEN_FLAGS =
    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP

internal class DirectMessageNotifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)
    private val channel = PushChannel.DIRECT.id

    @Synchronized
    fun show(push: DirectPush) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val group = "dm:${push.conversationId}"
        val previous = manager.activeNotifications.firstOrNull { it.tag == group }?.notification

        if ((previous?.extras?.getLong(MESSAGE_ID) ?: 0) >= push.messageId) return

        val generic = context.getString(R.string.notification_direct_generic_title)
        val senderName = push.sender ?: context.getString(R.string.notification_direct_default_sender)
        val preview = push.preview?.resolve(context)
        val style = preview?.let { text ->
            val you = context.getString(R.string.notification_direct_you_label)
            val history = previous?.let(NotificationCompat.MessagingStyle::extractMessagingStyleFromNotification)
                ?: NotificationCompat.MessagingStyle(Person.Builder().setName(you).build())
            val sender = Person.Builder().setKey(push.senderId.toString()).setName(senderName).build()

            history.addMessage(text, System.currentTimeMillis(), sender)
        }

        val safe = NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name)).setContentText(generic).build()
        val notification = NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_notification)
            .setStyle(style).setContentTitle(senderName).setContentText(preview ?: generic).setGroup(group)
            .setContentIntent(intent(push)).setAutoCancel(true).setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(safe).build()
        notification.extras.putLong(MESSAGE_ID, push.messageId)
        manager.notify(group, CHILD_ID, notification)
    }

    fun dismiss(conversationId: Long) { manager.cancel("dm:$conversationId", CHILD_ID) }

    fun postedConversations(): List<Long> = manager.activeNotifications.mapNotNull { item ->
        item.tag?.takeIf { it.startsWith("dm:") }?.removePrefix("dm:")?.toLongOrNull()
    }

    private fun intent(push: DirectPush): PendingIntent? {
        val component = context.packageManager.getLaunchIntentForPackage(context.packageName)?.component ?: return null
        val data = Uri.Builder().scheme("novelrealm").authority("messages").appendPath(push.recipientId.toString())
            .appendPath(push.conversationId.toString()).build()
        val intent = Intent().setComponent(component).setData(data).addFlags(OPEN_FLAGS)
        PushTarget(push.messageId, conversationId = push.conversationId, recipientId = push.recipientId).writeTo(intent)

        return PendingIntent.getActivity(context, CHILD_ID, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
