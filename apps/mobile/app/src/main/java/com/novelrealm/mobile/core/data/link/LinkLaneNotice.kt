package com.novelrealm.mobile.core.data.link

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ForegroundInfo
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.language.LocalizedContext

internal const val LINK_LANE_CHANNEL = "link_lane"
private const val NOTICE_ID = -401

/**
 * What an expedited run of the link lane shows while Android runs it as a foreground service, before Android 12, as
 * Mihon's workers give their foreground notification: silent, on a channel of low importance named in the app's
 * language, which this call creates or names again.
 */
fun linkLaneForeground(context: Context): ForegroundInfo {
    val localized = LocalizedContext(context)
    val channel = NotificationChannelCompat.Builder(LINK_LANE_CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
        .setName(localized.getString(R.string.notification_link_lane_channel_title))
        .build()

    NotificationManagerCompat.from(context).createNotificationChannel(channel)

    val notification = NotificationCompat.Builder(context, LINK_LANE_CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(localized.getString(R.string.notification_link_lane_message))
        .setOngoing(true)
        .setSilent(true)
        .setOnlyAlertOnce(true)
        .build()

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ForegroundInfo(NOTICE_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    } else {
        ForegroundInfo(NOTICE_ID, notification)
    }
}
