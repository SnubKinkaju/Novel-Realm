package com.novelrealm.mobile.feature.inbox.feed

import com.novelrealm.client.model.Kind
import com.novelrealm.client.model.MyCommentResponse
import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.client.model.SourceKind

private const val NO_BLOCK = -1

/** Where a notification or a comment of the user leads in the reader; a deleted novel or chapter leads nowhere. */
data class ChapterDestination(
    val novelId: Long,
    val chapterId: Long,
    val blockIndex: Int,
    val openComments: Boolean,
)

internal fun notificationDestination(notification: NotificationResponse): ChapterDestination? = chapterDestination(
    novelId = notification.novelId,
    chapterId = notification.chapterId,
    passageBlock = notification.blockIndex,
    isPassage = notification.commentKind == SourceKind.PASSAGE_COMMENT,
)

internal fun commentDestination(comment: MyCommentResponse): ChapterDestination? = chapterDestination(
    novelId = comment.novelId,
    chapterId = comment.chapterId,
    passageBlock = comment.blockIndex,
    isPassage = comment.kind == Kind.PASSAGE,
)

private fun chapterDestination(
    novelId: Long?,
    chapterId: Long?,
    passageBlock: Int?,
    isPassage: Boolean,
): ChapterDestination? {
    if (novelId == null || chapterId == null) return null

    val blockIndex = if (isPassage) passageBlock ?: NO_BLOCK else NO_BLOCK

    return ChapterDestination(novelId, chapterId, blockIndex, openComments = !isPassage)
}
