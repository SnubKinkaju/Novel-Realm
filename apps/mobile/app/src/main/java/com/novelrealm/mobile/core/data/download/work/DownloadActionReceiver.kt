// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the download actions of app/src/main/java/eu/kanade/tachiyomi/data/
// notification/NotificationReceiver.kt (ACTION_PAUSE_DOWNLOADS, ACTION_RESUME_DOWNLOADS, ACTION_CLEAR_DOWNLOADS).
// Modified for Novel Realm: a receiver of its own, which reaches the downloads through the application.
package com.novelrealm.mobile.core.data.download.work

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.novelrealm.mobile.core.data.download.manager.DownloadManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The application, which holds the downloads the buttons of their notifications act on. */
interface DownloadsOwner {
    val downloadManager: DownloadManager
    val downloadScope: CoroutineScope
}

/** The buttons of the download notifications: pause, resume, cancel everything. */
class DownloadActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val owner = context.applicationContext as? DownloadsOwner ?: return
        val manager = owner.downloadManager

        when (intent.action) {
            ACTION_PAUSE -> owner.downloadScope.launch { manager.pauseDownloads() }
            ACTION_RESUME -> manager.startDownloads()
            ACTION_CLEAR -> owner.downloadScope.launch { manager.clearQueue() }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.novelrealm.mobile.downloads.PAUSE"
        const val ACTION_RESUME = "com.novelrealm.mobile.downloads.RESUME"
        const val ACTION_CLEAR = "com.novelrealm.mobile.downloads.CLEAR"

        fun pending(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            context,
            action.hashCode(),
            Intent(context, DownloadActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
