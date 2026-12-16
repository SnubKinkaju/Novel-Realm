package com.novelrealm.mobile.app.notify.display

import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.novelrealm.client.model.NotificationType
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val SERVER_CHANNELS = setOf("direct_messages", "social", "reactions")

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class PushChannelTest {

    // The server skips a phone by the ids of its channels: they must stay the server's.
    @Test
    fun theIdsOfTheChannelsAreTheServers() {
        assertEquals(SERVER_CHANNELS, PushChannel.entries.map { it.id }.toSet())
    }

    @Test
    fun eachKindRingsOnItsChannel() {
        val channels = NotificationType.entries.associateWith(::channelOf)

        assertEquals(PushChannel.SOCIAL, channels[NotificationType.COMMENT_REPLY])
        assertEquals(PushChannel.SOCIAL, channels[NotificationType.MENTION])
        assertEquals(PushChannel.REACTIONS, channels[NotificationType.REACTION])
    }

    // The new chapters are the library update's to announce: the channel the server pushed them on leaves the settings.
    @Test
    fun theChannelOfTheChaptersTheServerPushedIsRemovedWhenTheChannelsAreCreated() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder("chapters", NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Chapters").build(),
        )

        createPushChannels(context)

        assertNull(manager.getNotificationChannelCompat("chapters"))
        assertEquals(SERVER_CHANNELS, manager.notificationChannelsCompat.map { it.id }.toSet())
    }
}
