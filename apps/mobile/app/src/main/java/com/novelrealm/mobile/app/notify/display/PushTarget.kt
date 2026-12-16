package com.novelrealm.mobile.app.notify.display

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.novelrealm.client.model.SourceKind

private const val EXTRA_PREFIX = "com.novelrealm.mobile.push."
private const val EXTRA_NOTIFICATION_ID = "${EXTRA_PREFIX}notificationId"
private const val EXTRA_NOVEL_ID = "${EXTRA_PREFIX}novelId"
private const val EXTRA_CHAPTER_ID = "${EXTRA_PREFIX}chapterId"
private const val EXTRA_COMMENT_ID = "${EXTRA_PREFIX}commentId"
private const val EXTRA_BLOCK = "${EXTRA_PREFIX}block"
private const val EXTRA_OPEN_COMMENTS = "${EXTRA_PREFIX}openComments"
private const val EXTRA_NOVEL_REF = "${EXTRA_PREFIX}novelRef"
private const val EXTRA_CHAPTER_REF = "${EXTRA_PREFIX}chapterRef"
private const val NONE = -1L
private const val OPEN_FLAGS =
    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP

/** The id of a notification the app posts by itself, which the server does not know: opening it marks nothing read. */
const val LOCAL_NOTIFICATION_ID = 0L

/**
 * Where the event of a notification happened, as the server names it; any of it may be gone. [novelRef] and
 * [chapterRef] are the JSON of the locators that find the novel and the chapter on the phone; a veiled chapter has
 * none.
 */
data class PushPlace(
    val novelId: Long?,
    val chapterId: Long?,
    val commentKind: SourceKind?,
    val blockIndex: Int?,
    val commentId: Long? = null,
    val novelRef: String? = null,
    val chapterRef: String? = null,
)

/**
 * Where a tap on a notification leads: the chapter in the reader, at the passage or at the discussion, and at its
 * comment when [commentId] is known; the page of the novel when [chapterId] is null; nowhere but the app when [novelId]
 * is null, the novel being gone. The ids are the server's, with the JSON of their locators [novelRef] and
 * [chapterRef], or the phone's own when [local], as the library update posts them.
 */
data class PushTarget(
    val notificationId: Long,
    val novelId: Long? = null,
    val chapterId: Long? = null,
    val block: Int? = null,
    val openComments: Boolean = false,
    val conversationId: Long? = null,
    val recipientId: Long? = null,
    val commentId: Long? = null,
    val local: Boolean = false,
    val novelRef: String? = null,
    val chapterRef: String? = null,
)

internal fun targetOf(notificationId: Long, place: PushPlace): PushTarget {
    val novelId = place.novelId
    val chapterId = place.chapterId
    val isPassage = place.commentKind == SourceKind.PASSAGE_COMMENT

    val novel = PushTarget(notificationId, novelId, novelRef = place.novelRef)
    val chapter = novel.copy(chapterId = chapterId, chapterRef = place.chapterRef)

    return when {
        novelId == null -> PushTarget(notificationId)
        chapterId == null -> novel
        isPassage -> chapter.copy(block = place.blockIndex,
            commentId = place.commentId.takeIf { place.blockIndex != null })
        else -> chapter.copy(openComments = true,
            commentId = place.commentId.takeIf { place.commentKind == SourceKind.CHAPTER_COMMENT })
    }
}

fun PushTarget.writeTo(intent: Intent): Intent = intent.apply {
    putExtra(EXTRA_NOTIFICATION_ID, notificationId)
    putExtra(EXTRA_NOVEL_ID, novelId ?: NONE)
    putExtra(EXTRA_CHAPTER_ID, chapterId ?: NONE)
    putExtra(EXTRA_COMMENT_ID, commentId ?: NONE)
    putExtra(EXTRA_BLOCK, block ?: NONE.toInt())
    putExtra(EXTRA_OPEN_COMMENTS, openComments)
    putExtra("${EXTRA_PREFIX}conversationId", conversationId ?: NONE)
    putExtra("${EXTRA_PREFIX}recipientId", recipientId ?: NONE)
    putExtra(EXTRA_NOVEL_REF, novelRef)
    putExtra(EXTRA_CHAPTER_REF, chapterRef)
}

/** The target an intent of a notification carries; null for any other intent, such as the launcher's. */
fun pushTargetOf(intent: Intent): PushTarget? {
    val notificationId = intent.getLongExtra(EXTRA_NOTIFICATION_ID, NONE).takeIf { it != NONE } ?: return null

    return PushTarget(
        notificationId = notificationId,
        conversationId = intent.getLongExtra("${EXTRA_PREFIX}conversationId", NONE).takeIf { it > 0 },
        recipientId = intent.getLongExtra("${EXTRA_PREFIX}recipientId", NONE).takeIf { it > 0 },
        novelId = intent.getLongExtra(EXTRA_NOVEL_ID, NONE).takeIf { it != NONE },
        chapterId = intent.getLongExtra(EXTRA_CHAPTER_ID, NONE).takeIf { it != NONE },
        commentId = intent.getLongExtra(EXTRA_COMMENT_ID, NONE).takeIf { it != NONE },
        block = intent.getIntExtra(EXTRA_BLOCK, NONE.toInt()).takeIf { it != NONE.toInt() },
        openComments = intent.getBooleanExtra(EXTRA_OPEN_COMMENTS, false),
        novelRef = intent.getStringExtra(EXTRA_NOVEL_REF),
        chapterRef = intent.getStringExtra(EXTRA_CHAPTER_REF),
    )
}

/**
 * Opens the activity of the app at [target], or simply the app when it is null, as a tap on a notification does: the
 * manifest launches it singleTop, so a running app receives the target in `onNewIntent`. The intent names no launcher
 * action, which Android would match to the running task and only bring forward, dropping the target. [request] keeps
 * the intents of notifications apart, their extras not counting.
 */
fun openAppIntent(context: Context, target: PushTarget?, request: Int): PendingIntent? {
    val component = context.packageManager.getLaunchIntentForPackage(context.packageName)?.component ?: return null
    val intent = Intent().setComponent(component).addFlags(OPEN_FLAGS)

    target?.writeTo(intent)

    return PendingIntent.getActivity(context, request, intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}
