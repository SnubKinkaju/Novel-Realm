package com.novelrealm.mobile.app.notify.direct

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.app.notify.delivery.PushComponentsOwner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
        val push = DirectPush(chat, id, recipient, 129, senderName, preview)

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
}
