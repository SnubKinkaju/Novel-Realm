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
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.novelrealm.client.model.DirectAlertResponse
import com.novelrealm.client.model.PreviewResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.app.notify.catchup.PushScheduler
import com.novelrealm.mobile.app.notify.catchup.URGENT_DIRECT_WORK
import com.novelrealm.mobile.app.notify.delivery.PushComponentsOwner
import com.novelrealm.mobile.app.notify.display.createPushChannels
import com.novelrealm.mobile.core.data.notification.PushStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DirectMessageNotifierTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    private val manager = NotificationManagerCompat.from(context)
    private val display = DirectMessageNotifier(context)
    private val store = PushStore(context.getSharedPreferences("direct_message_notifier_test", Context.MODE_PRIVATE))
    private val account = 128L
    private val sample = 4_294_967_297L
    private val sentAt = System.currentTimeMillis() - 10_000

    @Before
    fun prepare() {
        assumeTrue(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        createPushChannels(context)
        store.clear()
        store.startDirect(account, 0)
        manager.cancel("dm:$sample", 0)
        await(sample) { it == null }
    }

    @After
    fun cleanUp() {
        manager.cancel("dm:$sample", 0)
        store.clear()
    }

    @Test
    fun aRoutineRefreshDoesNotReplaceAnUrgentDelivery() {
        val scheduler = PushScheduler(context)
        val jobs = WorkManager.getInstance(context)
        scheduler.direct(urgent = true)

        val urgent = jobs.getWorkInfosForUniqueWork(URGENT_DIRECT_WORK).get().single()

        scheduler.direct()

        val kept = jobs.getWorkInfosForUniqueWork(URGENT_DIRECT_WORK).get().single()
        assertEquals(urgent.id, kept.id)
        assertNotEquals(WorkInfo.State.CANCELLED, kept.state)
    }

    @Test
    fun messagesShareOneNotificationThatOpensTheirConversation() {
        val chat = InstrumentationRegistry.getArguments().getString("conversation")?.toLong()

        if (chat != null) {
            deliverToSignedInAccount(chat)
        } else {
            val first = message(1, "First")
            replace(first)
            awaitText("First")
            replace(first, message(2, "Second"))
            assertEquals(listOf("First", "Second"), history(awaitText("Second")))
        }

        val tag = "dm:${chat ?: sample}"
        val notifications = manager.activeNotifications.filter { it.tag == tag }
        assertEquals(1, notifications.size)
        assertEquals(tag, notifications.single().notification.group)
        assertNotNull(notifications.single().notification.contentIntent)
    }

    @Test
    fun hiddenMessageDropsThePreviewAndConversationHistory() {
        replace(message(1, "Private text"))
        assertNotNull(history(awaitText("Private text")))

        replace(message(1, "Private text", "HIDDEN"))

        val hidden = awaitText(context.getString(R.string.notification_direct_generic_title))
        assertNull(NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(hidden))

        replace(message(2, "", "POST"))

        val attachment = context.getString(R.string.notification_direct_post)
        assertEquals(listOf(attachment), history(awaitText(attachment)))
    }

    @Test
    fun editingAndWithdrawingTheLastMessageUpdatesThePostedHistory() {
        val first = message(1, "First")
        replace(first, message(2, "Original"))
        assertEquals(listOf("First", "Original"), history(awaitText("Original")))

        replace(first, message(2, "Corrected"))
        assertEquals(listOf("First", "Corrected"), history(awaitText("Corrected")))

        replace(first)
        assertEquals(listOf("First"), history(awaitText("First")))
    }

    @Test
    fun readingElsewhereRemovesOnlyReadMessagesUntilTheConversationIsCaughtUp() {
        val next = message(2, "Next")
        replace(message(1, "Read elsewhere"), next)
        assertEquals(listOf("Read elsewhere", "Next"), history(awaitText("Next")))

        replace(next)

        val remaining = await(sample) { history(it) == listOf("Next") }
        assertEquals(listOf("Next"), history(remaining))

        display.replace(account, emptyList(), store)
        assertNull(await(sample) { it == null })
    }

    /** The optional device probe uses a real unread conversation and leaves its notification available to open. */
    private fun deliverToSignedInAccount(chat: Long) {
        val args = InstrumentationRegistry.getArguments()
        val recipient = args.getString("recipient") ?: "1"
        val id = args.getString("message") ?: "1"
        val components = (context as PushComponentsOwner).pushComponents

        components.onMessage(mapOf("payloadType" to "DIRECT_MESSAGE", "conversationId" to chat.toString(),
            "recipientId" to recipient, "messageId" to id, "senderId" to "129",
            "senderName" to "QaVoisin", "preview" to "Preview"))
        await(chat) { (it?.extras?.getLong("direct-message-id") ?: 0L) >= id.toLong() }
    }

    private fun message(id: Long, text: String, kind: String = "TEXT") =
        PreviewResponse(messageId = id, preview = text, previewKind = kind, sentAt = sentAt + id)

    private fun replace(vararg messages: PreviewResponse) {
        val alert = DirectAlertResponse(conversationId = sample, recipientId = account, senderId = 129,
            senderName = "Reader", messages = messages.toList())

        display.replace(account, listOf(alert), store)
    }

    private fun history(shown: Notification?): List<String>? = shown?.let {
        NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(it)?.messages?.map { row ->
            row.text.toString()
        }
    }

    private fun awaitText(expected: String): Notification = requireNotNull(await(sample) {
        it?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() == expected
    })

    private fun await(chat: Long, ready: (Notification?) -> Boolean): Notification? {
        val deadline = SystemClock.elapsedRealtime() + 15_000

        do {
            val shown = manager.activeNotifications.firstOrNull { it.tag == "dm:$chat" }?.notification

            if (ready(shown)) return shown

            SystemClock.sleep(50)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("The expected direct message notification state did not appear")
    }
}
