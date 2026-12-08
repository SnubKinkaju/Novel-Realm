// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.offline

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The buttons of the download notifications, as Mihon's NotificationReceiver: pause, resume, cancel everything. */
class DownloadActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as? OfflineComponentsOwner)?.offlineComponents?.onNotificationAction(intent.action)
    }

    companion object {
        const val ACTION_PAUSE = "com.novelrealm.mobile.downloads.PAUSE"
        const val ACTION_RESUME = "com.novelrealm.mobile.downloads.RESUME"
        const val ACTION_CLEAR = "com.novelrealm.mobile.downloads.CLEAR"

        fun pending(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(context,
            action.hashCode(), Intent(context, DownloadActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
