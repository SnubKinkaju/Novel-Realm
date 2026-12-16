package com.novelrealm.mobile.app.notify.display

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import com.novelrealm.client.model.NotificationType
import com.novelrealm.mobile.core.data.notification.DeviceChannels
import com.novelrealm.mobile.R

/**
 * The channels of the app in the settings of Android, where the user turns each kind of notification off. Their ids
 * are the server's: it skips a phone whose channel is off. [publicText] is what a secure lock screen shows, without
 * the names the notification carries.
 */
enum class PushChannel(val id: String, @StringRes val title: Int, val importance: Int,
    @StringRes val publicText: Int) {
    DIRECT("direct_messages", R.string.notification_channel_direct_title, NotificationManagerCompat.IMPORTANCE_HIGH,
        R.string.notification_direct_generic_title),
    SOCIAL("social", R.string.notification_channel_social_title, NotificationManagerCompat.IMPORTANCE_HIGH,
        R.string.notification_direct_generic_title),
    REACTIONS("reactions", R.string.notification_channel_reactions_title, NotificationManagerCompat.IMPORTANCE_DEFAULT,
        R.string.notification_unknown_title),
    ;

    /** The group the notifications of the channel gather under, with a summary, in the shade. */
    val group: String get() = "com.novelrealm.mobile.$id"
}

/**
 * A kind this version of the app does not know rings as a reply: the server only sends what a person did. The new
 * chapters are the phone's library update's to announce.
 */
internal fun channelOf(type: NotificationType): PushChannel? = when (type) {
    NotificationType.COMMENT_REPLY, NotificationType.MENTION -> PushChannel.SOCIAL
    NotificationType.REACTION -> PushChannel.REACTIONS
    NotificationType.UNKNOWN_DEFAULT_OPEN_API -> PushChannel.SOCIAL
}

/** The channel of the new chapters the server used to push, which the library update's own channel replaced. */
private const val RETIRED_CHAPTERS_CHANNEL = "chapters"

/** Creating a channel again changes nothing the user set: Android keeps their importance. */
fun createPushChannels(context: Context) {
    val channels = PushChannel.entries.map { channel ->
        NotificationChannelCompat.Builder(channel.id, channel.importance)
            .setName(context.getString(channel.title))
            .build()
    }

    val manager = NotificationManagerCompat.from(context)

    manager.createNotificationChannelsCompat(channels)
    manager.deleteNotificationChannel(RETIRED_CHAPTERS_CHANNEL)
}

/** What the user lets through, as the server is told; a channel not created yet counts as on. */
fun deviceChannels(context: Context): DeviceChannels {
    val manager = NotificationManagerCompat.from(context)

    fun isOn(channel: PushChannel): Boolean =
        manager.getNotificationChannelCompat(channel.id)?.importance != NotificationManagerCompat.IMPORTANCE_NONE

    return DeviceChannels(
        notificationsEnabled = manager.areNotificationsEnabled(),
        social = isOn(PushChannel.SOCIAL),
        reactions = isOn(PushChannel.REACTIONS),
    )
}
