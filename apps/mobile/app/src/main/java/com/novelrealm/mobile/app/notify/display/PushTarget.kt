package com.novelrealm.mobile.app.notify.display

import android.content.Intent
import com.novelrealm.client.model.NotificationType
import com.novelrealm.client.model.SourceKind

private const val EXTRA_PREFIX = "com.novelrealm.mobile.push."
private const val EXTRA_NOTIFICATION_ID = "${EXTRA_PREFIX}notificationId"
private const val EXTRA_NOVEL_ID = "${EXTRA_PREFIX}novelId"
private const val EXTRA_CHAPTER_ID = "${EXTRA_PREFIX}chapterId"
private const val EXTRA_COMMENT_ID = "${EXTRA_PREFIX}commentId"
private const val EXTRA_BLOCK = "${EXTRA_PREFIX}block"
private const val EXTRA_OPEN_COMMENTS = "${EXTRA_PREFIX}openComments"
private const val NONE = -1L

/** Where the event of a notification happened, as the server names it; any of it may be gone. */
data class PushPlace(
    val novelId: Long?,
    val chapterId: Long?,
    val commentKind: SourceKind?,
    val blockIndex: Int?,
    val commentId: Long? = null,
)

/**
 * Where a tap on a notification leads: the chapter in the reader, at the passage or at the discussion, and at its
 * comment when [commentId] is known; the page of the novel when [chapterId] is null; nowhere but the app when [novelId]
 * is null, the novel being gone.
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
)

internal fun targetOf(notificationId: Long, type: NotificationType, place: PushPlace): PushTarget {
    val novelId = place.novelId
    val chapterId = place.chapterId
    val isPassage = place.commentKind == SourceKind.PASSAGE_COMMENT

    return when {
        novelId == null -> PushTarget(notificationId)
        chapterId == null -> PushTarget(notificationId, novelId)
        type == NotificationType.NEW_CHAPTER -> PushTarget(notificationId, novelId, chapterId)
        isPassage -> PushTarget(notificationId, novelId, chapterId, block = place.blockIndex,
            commentId = place.commentId.takeIf { place.blockIndex != null })
        else -> PushTarget(notificationId, novelId, chapterId, openComments = true,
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
    )
}
