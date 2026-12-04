package com.novelrealm.mobile.ui.reader.comment.discussion

import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto

/** The threads followed by the next page; threads can move between two pages, so one already shown is not repeated. */
internal fun List<ChapterCommentDto>.withNextPage(page: List<ChapterCommentDto>): List<ChapterCommentDto> =
    (this + page).distinctBy { it.id }

/** A new thread goes first, where the reader looks for it right after writing it; a reply ends its thread. */
internal fun List<ChapterCommentDto>.withCreated(
    created: ChapterCommentDto,
    rootId: Long?,
): List<ChapterCommentDto> {
    if (rootId == null) return listOf(created) + this

    return map { thread ->
        if (thread.id == rootId) thread.copy(replies = thread.replies + created) else thread
    }
}

/** The threads with [updated] in place of its previous version, root or reply. */
internal fun List<ChapterCommentDto>.withReplaced(
    updated: ChapterCommentDto,
    rootId: Long?,
): List<ChapterCommentDto> = map { thread ->
    when (thread.id) {
        updated.id -> updated.copy(replies = thread.replies)
        rootId -> thread.copy(replies = thread.replies.map { if (it.id == updated.id) updated else it })
        else -> thread
    }
}

/**
 * The threads without the message [commentId]. A deleted root that still carries replies becomes a tombstone rather
 * than disappearing: its replies would otherwise go with it, which the soft deletion of the server avoids.
 */
internal fun List<ChapterCommentDto>.withoutComment(
    commentId: Long,
    rootId: Long?,
): List<ChapterCommentDto> {
    if (rootId != null && rootId != commentId) {
        return map { thread ->
            if (thread.id == rootId) thread.copy(replies = thread.replies.filterNot { it.id == commentId }) else thread
        }
    }

    return mapNotNull { thread ->
        when {
            thread.id != commentId -> thread
            thread.replies.isEmpty() -> null
            else -> thread.copy(body = null, deleted = true, mine = false, pseudo = null, avatarUrl = null)
        }
    }
}

/** The threads with the reactions the server returned copied onto the message they concern. */
internal fun List<ChapterCommentDto>.withReactions(updated: CommentReactionsDto): List<ChapterCommentDto> =
    updatingComment(updated.commentId) { it.copy(reactions = updated.reactions, myReactions = updated.myReactions) }

/** The threads with the votes the server returned copied onto the message they concern. */
internal fun List<ChapterCommentDto>.withVotes(updated: CommentVotesDto): List<ChapterCommentDto> =
    updatingComment(updated.commentId) {
        it.copy(likes = updated.likes, dislikes = updated.dislikes, myVote = updated.myVote)
    }

/**
 * The authors present in the discussion, at most [limit], without the reader, who does not mention themselves, and
 * without tombstones. It is local: the most frequent gesture, a bare `@`, costs no request.
 */
internal fun List<ChapterCommentDto>.participants(limit: Int): List<UserSearchDto> =
    flatMap { thread -> listOf(thread) + thread.replies }
        .filter { !it.mine && !it.deleted }
        .mapNotNull { comment -> participantOf(comment) }
        .distinctBy { it.id }
        .take(limit)

private fun participantOf(comment: ChapterCommentDto): UserSearchDto? {
    val userId = comment.userId
    val pseudo = comment.pseudo

    return if (userId == null || pseudo.isNullOrBlank()) null else UserSearchDto(userId, pseudo, comment.avatarUrl)
}

/**
 * The threads with [transform] applied to the message [commentId], searched at both levels: reactions and thumbs know
 * the id of their message, never its root.
 */
private fun List<ChapterCommentDto>.updatingComment(
    commentId: Long,
    transform: (ChapterCommentDto) -> ChapterCommentDto,
): List<ChapterCommentDto> = map { thread ->
    if (thread.id == commentId) {
        transform(thread)
    } else {
        thread.copy(replies = thread.replies.map { reply -> if (reply.id == commentId) transform(reply) else reply })
    }
}
