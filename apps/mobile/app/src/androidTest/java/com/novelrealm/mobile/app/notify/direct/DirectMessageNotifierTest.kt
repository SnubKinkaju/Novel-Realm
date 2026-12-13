package com.novelrealm.mobile.app.notify.direct

import android.Manifest
import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.app.notify.delivery.PushComponentsOwner
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DirectMessageNotifierTest {
    @Test
    fun messagesShareOneNotificationThatOpensTheirConversation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext.applicationContext
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        val args = InstrumentationRegistry.getArguments()
        val chat = args.getString("conversation")?.toLong() ?: 4294967297L
        val recipient = args.getString("recipient")?.toLong() ?: 1L
        val id = args.getString("message")?.toLong() ?: 1L
        val manager = NotificationManagerCompat.from(context)
        val display = DirectMessageNotifier(context)
        display.dismiss(chat)

        val senderName = "QaVoisin"
        val preview = "Nouveau message"
        val push = DirectPush(chat, id, recipient, 129, senderName, UiText.Raw(preview))

        if (args.containsKey("conversation")) {
            val components = (context as PushComponentsOwner).pushComponents
            components.onMessage(mapOf("payloadType" to "DIRECT_MESSAGE", "conversationId" to chat.toString(),
                "recipientId" to recipient.toString(), "messageId" to id.toString(), "senderId" to "129",
                "senderName" to senderName, "preview" to preview))
        } else {
            display.show(push)
            display.show(push.copy(messageId = id + 1))
        }

        instrumentation.waitForIdleSync()

        val notifications = manager.activeNotifications.filter { it.tag == "dm:$chat" }
        assertEquals(1, notifications.size)
        assertEquals("dm:$chat", notifications.single().notification.group)
        assertNotNull(notifications.single().notification.contentIntent)

        if (!args.containsKey("conversation")) display.dismiss(chat)
    }

    @Test
    fun hiddenMessageDropsThePreviewAndConversationHistory() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        val display = DirectMessageNotifier(context)
        val push = DirectPush(47, 1, 128, 129, "Reader", UiText.Raw("Private text"))
        display.dismiss(push.conversationId)

        try {
            display.show(push)

            val first = context.awaitText(push, "Private text")
            assertNotNull(NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(first))

            display.show(push.copy(messageId = 2, preview = null))

            val hidden = context.awaitText(push, context.getString(R.string.notification_direct_generic_title))
            assertNull(NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(hidden))

            val attachment = R.string.notification_direct_post
            display.show(push.copy(messageId = 3, preview = UiText.Resource(attachment)))

            val visible = context.awaitText(push, context.getString(attachment))
            val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(visible)
            assertEquals(listOf(context.getString(attachment)), style?.messages?.map { it.text.toString() })
        } finally {
            display.dismiss(push.conversationId)
        }
    }

    private fun Context.awaitText(push: DirectPush, expected: String): Notification {
        val notifications = NotificationManagerCompat.from(this)
        val deadline = SystemClock.elapsedRealtime() + 5_000

        do {
            val child = notifications.activeNotifications.firstOrNull { it.tag == "dm:${push.conversationId}" }
            val shown = child?.notification

            if (shown?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() == expected) return shown

            SystemClock.sleep(50)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("The expected direct message notification did not appear")
    }
}
