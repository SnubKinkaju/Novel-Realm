package com.novelrealm.mobile.app.notify.display

import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import com.novelrealm.client.model.NotificationType
import com.novelrealm.mobile.core.data.notification.DeviceChannels

/**
 * The channels of the app in the settings of Android, where the user turns each kind of notification off. Their ids
 * are the server's: it skips a phone whose channel is off. [publicText] is what a secure lock screen shows, without
 * the names the notification carries.
 */
enum class PushChannel(val id: String, val title: String, val importance: Int, val publicText: String) {
    DIRECT("direct_messages", "Messages privés", NotificationManagerCompat.IMPORTANCE_HIGH, "Nouveau message"),
    SOCIAL("social", "Réponses et mentions", NotificationManagerCompat.IMPORTANCE_HIGH, "Nouveau message"),
    REACTIONS("reactions", "Réactions", NotificationManagerCompat.IMPORTANCE_DEFAULT, "Nouvelle réaction"),
    CHAPTERS("chapters", "Nouveaux chapitres", NotificationManagerCompat.IMPORTANCE_DEFAULT, "Nouveaux chapitres"),
    ;

    /** The group the notifications of the channel gather under, with a summary, in the shade. */
    val group: String get() = "com.novelrealm.mobile.$id"
}

/** A kind this version of the app does not know rings as a reply: the server only sends what a person did. */
internal fun channelOf(type: NotificationType): PushChannel = when (type) {
    NotificationType.COMMENT_REPLY, NotificationType.MENTION -> PushChannel.SOCIAL
    NotificationType.REACTION -> PushChannel.REACTIONS
    NotificationType.NEW_CHAPTER -> PushChannel.CHAPTERS
    NotificationType.UNKNOWN_DEFAULT_OPEN_API -> PushChannel.SOCIAL
}

/** Creating a channel again changes nothing the user set: Android keeps their importance. */
fun createPushChannels(context: Context) {
    val channels = PushChannel.entries.map { channel ->
        NotificationChannelCompat.Builder(channel.id, channel.importance).setName(channel.title).build()
    }

    NotificationManagerCompat.from(context).createNotificationChannelsCompat(channels)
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
        chapters = isOn(PushChannel.CHAPTERS),
    )
}
