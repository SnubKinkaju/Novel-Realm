package com.novelrealm.mobile.data.remote.dto.discussion

import com.novelrealm.mobile.data.remote.dto.passage.EmojiTallyDto
import kotlinx.serialization.Serializable

/**
 * A comment at the end of a chapter. The server computes [mine] from the token, so the app needs no id of its own to
 * know which comments it may edit. A deleted comment that still has replies arrives as a tombstone: [deleted] is true,
 * its body and author are null, and its [replies] stay readable.
 */
@Serializable
data class ChapterCommentDto(
    val id: Long,
    val userId: Long? = null,
    val pseudo: String? = null,
    val avatarUrl: String? = null,
    val body: String? = null,
    val deleted: Boolean = false,
    val mine: Boolean = false,
    val edited: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val mentions: List<MentionDto> = emptyList(),
    val gifUrl: String? = null,
    val gifPreviewUrl: String? = null,
    val reactions: List<EmojiTallyDto> = emptyList(),
    val myReactions: List<String> = emptyList(),
    val likes: Long = 0,
    val dislikes: Long = 0,
    /** 1 for a thumb up, -1 for a thumb down, 0 when the user has not voted. */
    val myVote: Int = 0,
    val replies: List<ChapterCommentDto> = emptyList(),
)

/**
 * [handle] is the pseudo as the text had it when the comment was posted, the one to find in the body and highlight;
 * [pseudo] is the user's current pseudo, the one to show.
 */
@Serializable
data class MentionDto(
    val userId: Long,
    val handle: String = "",
    val pseudo: String? = null,
)

/**
 * The server attaches a reply to the root of its thread whatever [parentId] it answers, and checks the mentions again:
 * at most five, never oneself, and each `@pseudo` really in the text. With a GIF, [body] may be empty.
 */
@Serializable
data class CreateCommentRequestDto(
    val body: String,
    val parentId: Long? = null,
    val mentionedUserIds: List<Long> = emptyList(),
    val gifUrl: String? = null,
    val gifPreviewUrl: String? = null,
)

@Serializable
data class UpdateCommentRequestDto(
    val body: String,
)

@Serializable
data class CommentCountDto(
    val count: Long = 0,
)

/** A user may add several emojis to one comment, of a chapter or of a passage. */
@Serializable
data class ReactToCommentRequestDto(
    val emoji: String,
)

/** The reactions of a comment after a gesture, enough to refresh it without reloading the thread. */
@Serializable
data class CommentReactionsDto(
    val commentId: Long,
    val reactions: List<EmojiTallyDto> = emptyList(),
    val myReactions: List<String> = emptyList(),
)

/**
 * The vote on a comment of a chapter or of a passage: [value] is 1 or -1. Voting the same way again withdraws the vote,
 * so a neutral vote is a result, never a value sent.
 */
@Serializable
data class VoteRequestDto(
    val value: Int,
)

/** The votes of a comment after a gesture, enough to refresh it without reloading the thread. */
@Serializable
data class CommentVotesDto(
    val commentId: Long,
    val likes: Long = 0,
    val dislikes: Long = 0,
    val myVote: Int = 0,
)
