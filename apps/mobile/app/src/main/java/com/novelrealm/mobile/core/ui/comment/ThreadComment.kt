package com.novelrealm.mobile.ui.comments

import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.MentionDto
import com.novelrealm.mobile.data.remote.dto.passage.EmojiTallyDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto

/** An emoji reaction on a message: the emoji, how many readers set it, and whether the reader is one of them. */
data class ThreadReaction(
    val emoji: String,
    val count: Long,
    val mine: Boolean,
)

/**
 * A message of a thread, whatever table it comes from. End-of-chapter and passage comments have different DTOs but
 * share one thread, the same on every screen: they meet here.
 */
data class ThreadComment(
    val id: Long,
    val userId: Long?,
    val pseudo: String?,
    val avatarUrl: String?,
    val body: String,
    val mentions: List<MentionDto> = emptyList(),
    val gifUrl: String? = null,
    val gifPreviewUrl: String? = null,
    val createdAt: String? = null,
    val mine: Boolean = false,
    val edited: Boolean = false,
    /** A tombstone: the message is deleted but its replies still live. */
    val deleted: Boolean = false,
    val spoiler: Boolean = false,
    val reactions: List<ThreadReaction> = emptyList(),
    val likeCount: Long = 0,
    val dislikeCount: Long = 0,
    /** The direction of the reader's own vote: +1, -1, or 0 when the reader has not voted. */
    val myVote: Int = 0,
    val replies: List<ThreadComment> = emptyList(),
)

fun ChapterCommentDto.toThreadComment(): ThreadComment = ThreadComment(
    id = id,
    userId = userId,
    pseudo = pseudo,
    avatarUrl = avatarUrl,
    body = body.orEmpty(),
    mentions = mentions,
    gifUrl = gifUrl,
    gifPreviewUrl = gifPreviewUrl,
    createdAt = createdAt,
    mine = mine,
    edited = edited,
    deleted = deleted,
    reactions = threadReactions(reactions, myReactions),
    likeCount = likes,
    dislikeCount = dislikes,
    myVote = myVote,
    replies = replies.map { it.toThreadComment() },
)

fun PassageCommentDto.toThreadComment(): ThreadComment = ThreadComment(
    id = id,
    userId = userId,
    pseudo = pseudo,
    avatarUrl = avatarUrl,
    body = body,
    mentions = mentions,
    gifUrl = gifUrl,
    gifPreviewUrl = gifPreviewUrl,
    createdAt = createdAt,
    mine = mine,
    spoiler = spoiler,
    reactions = threadReactions(reactions, myReactions),
    likeCount = likes,
    dislikeCount = dislikes,
    myVote = myVote,
    replies = replies.map { it.toThreadComment() },
)

/**
 * The person a reply addresses, when it is not the author of the thread; null otherwise.
 *
 * The server attaches every reply to the root, so the mention inserted when replying is the only trace of the person
 * aimed at, and it carries an id, so it survives a rename. A reply to the root gets no label: it is the default case.
 */
internal fun replyTargetOf(reply: ThreadComment, root: ThreadComment): String? =
    reply.mentions.firstOrNull()
        ?.takeIf { mention -> mention.userId != root.userId && mention.userId != reply.userId }
        ?.let(::mentionDisplayName)

/** The current pseudo, or failing that (account deleted since) the handle as it was written in the message. */
private fun mentionDisplayName(mention: MentionDto): String? =
    mention.pseudo?.takeIf { it.isNotBlank() } ?: mention.handle.takeIf { it.isNotBlank() }

private fun threadReactions(tallies: List<EmojiTallyDto>, myEmojis: List<String>): List<ThreadReaction> {
    val mine = myEmojis.toSet()

    return tallies.map { ThreadReaction(it.emoji, it.count, it.emoji in mine) }
}
