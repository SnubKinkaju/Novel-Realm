package com.novelrealm.mobile.ui.reader.passage.social

import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.passage.BlockActivityDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageReactionDto

private const val MAX_THREAD_PARTICIPANTS = 8

/** Whether [reaction], the server's answer to a tap on [emoji] over [blockIndex], adds the emoji to the block. */
internal fun Map<Int, BlockActivityDto>.isReactionAdded(
    blockIndex: Int,
    emoji: String,
    reaction: PassageReactionDto,
): Boolean {
    val hadBefore = this[blockIndex]?.myReactions?.contains(emoji) == true

    return !hadBefore && emoji in reaction.myReactions
}

internal fun Map<Int, BlockActivityDto>.withReaction(
    blockIndex: Int,
    reaction: PassageReactionDto,
): Map<Int, BlockActivityDto> {
    val block = blockOrEmpty(blockIndex).copy(reactions = reaction.reactions, myReactions = reaction.myReactions)

    return withBlock(block)
}

/**
 * The activity once [change] comments were added to or removed from [blockIndex], rather than asking the server for
 * the counts of the whole chapter again for one comment.
 */
internal fun Map<Int, BlockActivityDto>.withCommentCountChange(
    blockIndex: Int,
    change: Int,
): Map<Int, BlockActivityDto> {
    val previous = blockOrEmpty(blockIndex)
    val count = (previous.commentCount + change).coerceAtLeast(0)

    return withBlock(previous.copy(commentCount = count))
}

private fun Map<Int, BlockActivityDto>.blockOrEmpty(blockIndex: Int): BlockActivityDto =
    (this[blockIndex] ?: BlockActivityDto(blockIndex = blockIndex)).copy(blockIndex = blockIndex)

/** A block with neither reaction nor comment leaves the map, so that no empty mark is drawn under it. */
private fun Map<Int, BlockActivityDto>.withBlock(block: BlockActivityDto): Map<Int, BlockActivityDto> =
    if (block.reactions.isEmpty() && block.commentCount == 0L) {
        this - block.blockIndex
    } else {
        this + (block.blockIndex to block)
    }

internal fun List<PassageCommentDto>.withReactions(updated: CommentReactionsDto): List<PassageCommentDto> =
    withComment(updated.commentId) { comment ->
        comment.copy(reactions = updated.reactions, myReactions = updated.myReactions)
    }

internal fun List<PassageCommentDto>.withVotes(updated: CommentVotesDto): List<PassageCommentDto> =
    withComment(updated.commentId) { comment ->
        comment.copy(likes = updated.likes, dislikes = updated.dislikes, myVote = updated.myVote)
    }

/** The reaction bar only knows the id of the comment, never its root: both levels of the thread are searched. */
private fun List<PassageCommentDto>.withComment(
    commentId: Long,
    transform: (PassageCommentDto) -> PassageCommentDto,
): List<PassageCommentDto> = map { root ->
    if (root.id == commentId) {
        transform(root)
    } else {
        root.copy(replies = root.replies.map { reply -> if (reply.id == commentId) transform(reply) else reply })
    }
}

/** The authors of the thread, the reader excluded, offered when `@` is typed alone: no request is needed. */
internal fun List<PassageCommentDto>.participants(): List<UserSearchDto> =
    flatMap { comment -> listOf(comment) + comment.replies }
        .mapNotNull { comment -> comment.asMentionCandidate() }
        .distinctBy { candidate -> candidate.id }
        .take(MAX_THREAD_PARTICIPANTS)

/** The author of a comment as a mention, or `null` for the reader's own comments and anonymous ones. */
internal fun PassageCommentDto.asMentionCandidate(): UserSearchDto? {
    val authorId = userId
    val authorPseudo = pseudo

    return if (mine || authorId == null || authorPseudo.isNullOrBlank()) {
        null
    } else {
        UserSearchDto(id = authorId, pseudo = authorPseudo, avatarUrl = avatarUrl)
    }
}
