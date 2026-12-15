// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.libraryupdate

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

private const val PREFIX = "com.novelrealm.mobile.libraryupdate."
private const val EXTRA_NOVEL_ID = "${PREFIX}novelId"
private const val EXTRA_CHAPTER_IDS = "${PREFIX}chapterIds"

/** What a button of a notification of the update asks: stop it, or mark read or download the chapters it found. */
sealed interface LibraryUpdateAction {
    data object Cancel : LibraryUpdateAction

    data class MarkRead(val novelId: Long, val chapterIds: List<Long>) : LibraryUpdateAction

    data class Download(val novelId: Long, val chapterIds: List<Long>) : LibraryUpdateAction
}

/** The buttons of the notifications of the update, as Mihon's NotificationReceiver: Cancel, Mark as read, Download. */
class LibraryUpdateActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = actionOf(intent) ?: return

        (context.applicationContext as? LibraryUpdateComponentsOwner)?.libraryUpdateComponents?.onAction(action)
    }

    companion object {
        const val ACTION_CANCEL = "${PREFIX}CANCEL"
        const val ACTION_MARK_READ = "${PREFIX}MARK_READ"
        const val ACTION_DOWNLOAD = "${PREFIX}DOWNLOAD"

        fun cancel(context: Context): PendingIntent = pending(context, intentOf(context, ACTION_CANCEL), 0)

        fun markRead(context: Context, novelId: Long, chapterIds: List<Long>): PendingIntent =
            pending(context, chaptersIntent(context, ACTION_MARK_READ, novelId, chapterIds), novelId)

        fun download(context: Context, novelId: Long, chapterIds: List<Long>): PendingIntent =
            pending(context, chaptersIntent(context, ACTION_DOWNLOAD, novelId, chapterIds), novelId)

        internal fun actionOf(intent: Intent): LibraryUpdateAction? {
            val novelId = intent.getLongExtra(EXTRA_NOVEL_ID, -1)
            val chapterIds = intent.getLongArrayExtra(EXTRA_CHAPTER_IDS)?.toList().orEmpty()

            return when (intent.action) {
                ACTION_CANCEL -> LibraryUpdateAction.Cancel
                ACTION_MARK_READ -> LibraryUpdateAction.MarkRead(novelId, chapterIds).takeIf { novelId > 0 }
                ACTION_DOWNLOAD -> LibraryUpdateAction.Download(novelId, chapterIds).takeIf { novelId > 0 }
                else -> null
            }
        }

        private fun intentOf(context: Context, action: String) =
            Intent(context, LibraryUpdateActionReceiver::class.java).setAction(action)

        private fun chaptersIntent(context: Context, action: String, novelId: Long, chapterIds: List<Long>) =
            intentOf(context, action).putExtra(EXTRA_NOVEL_ID, novelId)
                .putExtra(EXTRA_CHAPTER_IDS, chapterIds.toLongArray())

        // The extras of an intent do not tell two pending intents apart: the request code does, per novel and button.
        private fun pending(context: Context, intent: Intent, novelId: Long): PendingIntent =
            PendingIntent.getBroadcast(context, "${intent.action}:$novelId".hashCode(), intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
