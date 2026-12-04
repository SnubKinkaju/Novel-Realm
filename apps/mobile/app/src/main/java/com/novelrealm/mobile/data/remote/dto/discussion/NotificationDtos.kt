package com.novelrealm.mobile.data.remote.dto.discussion

import kotlinx.serialization.Serializable

/**
 * A notification, with what it takes to open it: [chapterId] opens the reader, [commentKind] says whether the thread is
 * at the end of the chapter (`CHAPTER_COMMENT`) or on a passage (`PASSAGE_COMMENT`), and [blockIndex] is the paragraph
 * as it was shown when the event happened. The actor, novel and chapter are nullable: a deleted account or novel leaves
 * the notification in place, only less clickable. [type] is `COMMENT_REPLY` or `MENTION`.
 */
@Serializable
data class NotificationDto(
    val id: Long,
    val type: String = "",
    val actorId: Long? = null,
    val actorPseudo: String? = null,
    val actorAvatarUrl: String? = null,
    val novelId: Long? = null,
    val novelTitle: String? = null,
    val novelCoverUrl: String? = null,
    val chapterId: Long? = null,
    val chapterNumber: Int? = null,
    val chapterTitle: String? = null,
    val commentKind: String? = null,
    val commentId: Long? = null,
    val blockIndex: Int? = null,
    val excerpt: String? = null,
    val read: Boolean = false,
    val createdAt: String? = null,
)

@Serializable
data class UnreadCountDto(
    val count: Long = 0,
)
