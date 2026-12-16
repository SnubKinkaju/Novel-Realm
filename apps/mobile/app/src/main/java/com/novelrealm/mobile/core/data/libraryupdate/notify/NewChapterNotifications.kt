// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/library/LibraryUpdateNotifier.kt.
// Modified for Novel Realm: the new chapters part of the notifier, apart; the cover drawn without the hardware
// bitmaps a notification cannot hold; each notification of a novel is tagged with the profile it was posted for, and
// opens a local target of that profile.
package com.novelrealm.mobile.core.data.libraryupdate.notify

import android.Manifest
import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.toBitmap
import coil3.transform.CircleCropTransformation
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.libraryupdate.run.UpdatedNovel
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.designsystem.text.resolve

internal const val CHAPTERS_CHANNEL = "library_new_chapters"
internal const val NEW_CHAPTERS_ID = -301
private const val NEW_CHAPTERS_GROUP = "com.novelrealm.mobile.library_update"
private const val NOVEL_TAG_PREFIX = "library-update:"
private const val TITLE_LENGTH = 45
private const val ICON_SIZE = 192

/** Mihon offers to download the new chapters of a notification up to this many. */
internal const val CHAPTERS_TO_DOWNLOAD = 15

/**
 * The new chapters of an update: a summary, then one notification per novel, which opens its first new chapter, with
 * Mark as read, View chapters and Download, its cover as Mihon's. [cover] draws a novel's cover in a circle.
 */
internal class NewChapterNotifications(
    private val context: Context,
    private val manager: NotificationManagerCompat,
    private val cover: suspend (Novel) -> Bitmap? = { coverOf(context, it) },
) {

    /** A summary of the novels with new chapters, then one notification per novel, for [profile]. */
    suspend fun show(novels: List<UpdatedNovel>, profile: String) {
        if (novels.isEmpty()) return

        manager.post(context, NEW_CHAPTERS_ID, summaryOf(novels))
        novels.forEach {
            manager.post(context, NEW_CHAPTERS_ID, novelOf(it, profile), tag = tagOf(profile, it.novel.id))
        }
    }

    fun dismiss(profile: String, novelId: Long) = manager.cancel(tagOf(profile, novelId), NEW_CHAPTERS_ID)

    private fun summaryOf(novels: List<UpdatedNovel>): Notification {
        val single = novels.singleOrNull()

        return chaptersBuilder()
            .setContentTitle(context.getString(R.string.notification_library_new_chapters_title))
            .setContentText(single?.novel?.title?.chop(TITLE_LENGTH) ?: context.resources.getQuantityString(
                R.plurals.notification_library_new_chapters_summary, novels.size, novels.size))
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText(novels.joinToString("\n") { it.novel.title.chop(TITLE_LENGTH) }))
            .setGroupSummary(true)
            .setContentIntent(openLocalIntent(context, null, NEW_CHAPTERS_ID))
            .build()
    }

    private suspend fun novelOf(updated: UpdatedNovel, profile: String): Notification {
        val novelId = updated.novel.id
        val description = chaptersDescription(updated.chapters).resolve(context)
        val ids = updated.chapters.map { it.id }
        // The site lists the newest first: the first new chapter is the one it lists last
        val first = updated.chapters.maxByOrNull { it.sourceOrder }?.id
        val action = ChapterButton(profile, novelId, ids)
        val builder = chaptersBuilder()
            .setContentTitle(updated.novel.title)
            .setLargeIcon(cover(updated.novel))
            .setContentText(description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(description))
            .setContentIntent(openLocalIntent(context, LocalTarget(novelId, first, profile), requestOf(action, "open")))
            .addAction(0, context.getString(R.string.notification_library_mark_read_label),
                LibraryUpdateReceiver.markRead(context, action))
            .addAction(0, context.getString(R.string.notification_library_view_chapters_label),
                openLocalIntent(context, LocalTarget(novelId, null, profile), requestOf(action, "view")))

        if (ids.size <= CHAPTERS_TO_DOWNLOAD) {
            builder.addAction(0, context.getString(R.string.notification_library_download_label),
                LibraryUpdateReceiver.download(context, action))
        }

        return builder.build()
    }

    // The new chapters ring in a group of their own, without their names on a locked screen.
    private fun chaptersBuilder() = NotificationCompat.Builder(context, CHAPTERS_CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setGroup(NEW_CHAPTERS_GROUP)
        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setPublicVersion(NotificationCompat.Builder(context, CHAPTERS_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.notification_library_new_chapters_title))
            .build())
        .setAutoCancel(true)
}

/** Mihon's getMangaIcon: the cover of [novel], cropped to a circle, or none when it cannot be drawn. */
private suspend fun coverOf(context: Context, novel: Novel): Bitmap? {
    val request = ImageRequest.Builder(context)
        .data(novel)
        .transformations(CircleCropTransformation())
        .size(ICON_SIZE)
        .allowHardware(false)
        .build()

    return context.imageLoader.execute(request).image?.toBitmap()
}

/** Posts [notification], unless the member refused the notifications. */
internal fun NotificationManagerCompat.post(
    context: Context,
    id: Int,
    notification: Notification,
    tag: String? = null,
) {
    val refused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

    if (!refused) notify(tag, id, notification)
}

private fun tagOf(profile: String, novelId: Long) = "$NOVEL_TAG_PREFIX$profile:$novelId"

private fun requestOf(action: ChapterButton, button: String): Int =
    "${tagOf(action.profile, action.novelId)}:$button".hashCode()

internal fun String.chop(length: Int): String = if (this.length <= length) this else take(length - 1) + "…"
