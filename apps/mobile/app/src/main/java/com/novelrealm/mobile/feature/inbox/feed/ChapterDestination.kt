package com.novelrealm.mobile.feature.inbox.feed

import com.novelrealm.client.model.SocialNoticeResponse

private const val CHAPTER_COMMENT = "CHAPTER_COMMENT"
private const val PASSAGE_COMMENT = "PASSAGE_COMMENT"

/**
 * The chapter a notification opens in the reader, and the comment to show highlighted there: in the « Commentaires »
 * of [blockIndex], or in the discussion under the chapter when [blockIndex] is null. Chapter and passage comment IDs
 * can overlap, so the comment comes with its place.
 */
data class ChapterDestination(
    val novelId: Long,
    val chapterId: Long,
    val blockIndex: Int? = null,
    val commentId: Long? = null,
)

internal fun notificationDestination(notice: SocialNoticeResponse): ChapterDestination? {
    val novel = notice.novelId
    val chapter = notice.chapterId

    if (novel == null || chapter == null) return null

    val base = ChapterDestination(novel, chapter)

    return when (notice.kind) {
        "NEW_CHAPTER" -> base
        "MENTION", "REACTION", "COMMENT_REPLY" -> base.commentTarget(notice)
        else -> null
    }
}

private fun ChapterDestination.commentTarget(notice: SocialNoticeResponse): ChapterDestination? {
    val id = notice.commentId ?: return null

    return when (notice.commentKind) {
        CHAPTER_COMMENT -> copy(commentId = id)
        PASSAGE_COMMENT -> notice.blockIndex?.let { copy(blockIndex = it, commentId = id) }
        else -> null
    }
}
