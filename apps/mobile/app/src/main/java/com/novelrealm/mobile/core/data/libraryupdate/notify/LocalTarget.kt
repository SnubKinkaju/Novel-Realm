package com.novelrealm.mobile.core.data.libraryupdate.notify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

private const val EXTRA_PREFIX = "com.novelrealm.mobile.local."
private const val EXTRA_NOVEL_ID = "${EXTRA_PREFIX}novelId"
private const val EXTRA_CHAPTER_ID = "${EXTRA_PREFIX}chapterId"
private const val EXTRA_PROFILE = "${EXTRA_PREFIX}profile"
private const val NONE = -1L
private const val OPEN_FLAGS =
    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP

/**
 * A place of the phone's own database a notification opens: a novel's page, or one of its chapters in the reader when
 * [chapterId] is set. The ids are those of the [profile] the notification was posted for, so a tap while another
 * profile is open leads nowhere.
 */
data class LocalTarget(val novelId: Long, val chapterId: Long?, val profile: String)

fun LocalTarget.writeTo(intent: Intent): Intent = intent.apply {
    putExtra(EXTRA_NOVEL_ID, novelId)
    putExtra(EXTRA_CHAPTER_ID, chapterId ?: NONE)
    putExtra(EXTRA_PROFILE, profile)
}

/** The local target an intent carries; null for any other intent. */
fun localTargetOf(intent: Intent): LocalTarget? {
    val novelId = intent.getLongExtra(EXTRA_NOVEL_ID, NONE)
    val profile = intent.getStringExtra(EXTRA_PROFILE)
    val chapterId = intent.getLongExtra(EXTRA_CHAPTER_ID, NONE).takeIf { it > 0 }

    return if (novelId > 0 && profile != null) LocalTarget(novelId, chapterId, profile) else null
}

/**
 * Opens the activity of the app at [target], or simply the app when it is null, as the push notifications do: the
 * activity is singleTop, so a running app receives the target in `onNewIntent`. [request] keeps the intents apart.
 */
fun openLocalIntent(context: Context, target: LocalTarget?, request: Int): PendingIntent? {
    val component = context.packageManager.getLaunchIntentForPackage(context.packageName)?.component ?: return null
    val intent = Intent().setComponent(component).addFlags(OPEN_FLAGS)

    target?.writeTo(intent)

    return PendingIntent.getActivity(context, request, intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}
