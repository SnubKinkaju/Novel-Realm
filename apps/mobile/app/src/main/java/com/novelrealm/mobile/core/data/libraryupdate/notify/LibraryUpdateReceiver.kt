// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/notification/
// NotificationReceiver.kt.
// Modified for Novel Realm: only the buttons of the library update (cancel, mark as read, download); opening a novel
// or a chapter is the activity's intent; every button names the profile its ids belong to.
package com.novelrealm.mobile.core.data.libraryupdate.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

private const val PREFIX = "com.novelrealm.mobile.libraryupdate."
private const val EXTRA_PROFILE = "${PREFIX}profile"
private const val EXTRA_NOVEL_ID = "${PREFIX}novelId"
private const val EXTRA_CHAPTER_IDS = "${PREFIX}chapterIds"

/** The new chapters of a novel a button of its notification acts on, in the [profile] they were found for. */
data class ChapterButton(val profile: String, val novelId: Long, val chapterIds: List<Long>)

/** What a button of a notification of the update asks. */
sealed interface LibraryUpdateAction {
    data object Cancel : LibraryUpdateAction

    data class MarkRead(val chapters: ChapterButton) : LibraryUpdateAction

    data class Download(val chapters: ChapterButton) : LibraryUpdateAction
}

/** The application, which holds what the buttons of the library update act on. */
interface LibraryUpdateOwner {
    fun onLibraryUpdateAction(action: LibraryUpdateAction)
}

/** The buttons of the notifications of the library update, as Mihon's NotificationReceiver has them. */
class LibraryUpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = actionOf(intent) ?: return

        (context.applicationContext as? LibraryUpdateOwner)?.onLibraryUpdateAction(action)
    }

    companion object {
        const val ACTION_CANCEL = "${PREFIX}CANCEL"
        const val ACTION_MARK_READ = "${PREFIX}MARK_READ"
        const val ACTION_DOWNLOAD = "${PREFIX}DOWNLOAD"

        fun cancel(context: Context): PendingIntent = pending(context, intentOf(context, ACTION_CANCEL), ACTION_CANCEL)

        fun markRead(context: Context, chapters: ChapterButton): PendingIntent =
            pending(context, chaptersIntent(context, ACTION_MARK_READ, chapters), keyOf(ACTION_MARK_READ, chapters))

        fun download(context: Context, chapters: ChapterButton): PendingIntent =
            pending(context, chaptersIntent(context, ACTION_DOWNLOAD, chapters), keyOf(ACTION_DOWNLOAD, chapters))

        fun actionOf(intent: Intent): LibraryUpdateAction? {
            val profile = intent.getStringExtra(EXTRA_PROFILE)
            val novelId = intent.getLongExtra(EXTRA_NOVEL_ID, -1)
            val chapterIds = intent.getLongArrayExtra(EXTRA_CHAPTER_IDS)?.toList().orEmpty()
            val chapters = profile?.takeIf { novelId > 0 }?.let { ChapterButton(it, novelId, chapterIds) }

            return when (intent.action) {
                ACTION_CANCEL -> LibraryUpdateAction.Cancel
                ACTION_MARK_READ -> chapters?.let(LibraryUpdateAction::MarkRead)
                ACTION_DOWNLOAD -> chapters?.let(LibraryUpdateAction::Download)
                else -> null
            }
        }

        private fun intentOf(context: Context, action: String) =
            Intent(context, LibraryUpdateReceiver::class.java).setAction(action)

        private fun chaptersIntent(context: Context, action: String, chapters: ChapterButton) =
            intentOf(context, action)
                .putExtra(EXTRA_PROFILE, chapters.profile)
                .putExtra(EXTRA_NOVEL_ID, chapters.novelId)
                .putExtra(EXTRA_CHAPTER_IDS, chapters.chapterIds.toLongArray())

        private fun keyOf(action: String, chapters: ChapterButton) = "$action:${chapters.profile}:${chapters.novelId}"

        // The extras of an intent do not tell two pending intents apart: the request code does, per novel and button.
        private fun pending(context: Context, intent: Intent, key: String): PendingIntent =
            PendingIntent.getBroadcast(context, key.hashCode(), intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
