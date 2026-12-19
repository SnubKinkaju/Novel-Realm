package com.novelrealm.mobile.feature.reader.comment.discussion

import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.CommentReactionsResponse
import com.novelrealm.client.model.CommentVotesResponse
import com.novelrealm.client.model.UserSearchResponse

/** The threads followed by the next page; threads can move between two pages, so one already shown is not repeated. */
internal fun List<ChapterCommentResponse>.withNextPage(
    page: List<ChapterCommentResponse>,
): List<ChapterCommentResponse> =
    (this + page).distinctBy { it.id }

/** A new thread goes first, where the reader looks for it right after writing it; a reply ends its thread. */
internal fun List<ChapterCommentResponse>.withCreated(
    created: ChapterCommentResponse,
    rootId: Long?,
): List<ChapterCommentResponse> {
    if (rootId == null) return listOf(created) + this

    return map { thread ->
        if (thread.id == rootId) thread.copy(replies = thread.replies + created) else thread
    }
}

/** The threads with [updated] in place of its previous version, root or reply. */
internal fun List<ChapterCommentResponse>.withReplaced(
    updated: ChapterCommentResponse,
    rootId: Long?,
): List<ChapterCommentResponse> = map { thread ->
    when (thread.id) {
        updated.id -> updated.copy(replies = thread.replies)
        rootId -> thread.copy(replies = thread.replies.map { if (it.id == updated.id) updated else it })
        else -> thread
    }
}

/**
 * The threads without the message [commentId]. A deleted root takes its whole thread with it, as the server deletes its
 * replies with it.
 */
internal fun List<ChapterCommentResponse>.withoutComment(
    commentId: Long,
    rootId: Long?,
): List<ChapterCommentResponse> {
    if (rootId != null && rootId != commentId) {
        return map { thread ->
            if (thread.id == rootId) thread.copy(replies = thread.replies.filterNot { it.id == commentId }) else thread
        }
    }

    return filterNot { it.id == commentId }
}

/** How many messages deleting [commentId] removes: a root goes with its replies. */
internal fun List<ChapterCommentResponse>.messagesRemovedBy(commentId: Long, rootId: Long?): Int {
    if (rootId != null && rootId != commentId) return 1

    return firstOrNull { it.id == commentId }?.let { 1 + it.replies.size } ?: 1
}

/** The threads with the reactions the server returned copied onto the message they concern. */
internal fun List<ChapterCommentResponse>.withReactions(
    updated: CommentReactionsResponse,
): List<ChapterCommentResponse> =
    updatingComment(updated.commentId) { it.copy(reactions = updated.reactions, myReactions = updated.myReactions) }

/** The threads with the votes the server returned copied onto the message they concern. */
internal fun List<ChapterCommentResponse>.withVotes(updated: CommentVotesResponse): List<ChapterCommentResponse> =
    updatingComment(updated.commentId) {
        it.copy(likes = updated.likes, dislikes = updated.dislikes, myVote = updated.myVote)
    }

/** The votes of the message [commentId], root or reply, as the server would answer them; null when it is not shown. */
internal fun List<ChapterCommentResponse>.votesOf(commentId: Long): CommentVotesResponse? =
    flatMap { thread -> listOf(thread) + thread.replies }
        .firstOrNull { it.id == commentId }
        ?.let { CommentVotesResponse(commentId = it.id, dislikes = it.dislikes, likes = it.likes, myVote = it.myVote) }

/**
 * The authors present in the discussion, at most [limit], without the reader, who does not mention themselves, and
 * without tombstones. It is local: the most frequent gesture, a bare `@`, costs no request.
 */
internal fun List<ChapterCommentResponse>.participants(limit: Int): List<UserSearchResponse> =
    flatMap { thread -> listOf(thread) + thread.replies }
        .filter { !it.mine && !it.deleted && !it.authorDeleted }
        .mapNotNull { comment -> participantOf(comment) }
        .distinctBy { it.id }
        .take(limit)

private fun participantOf(comment: ChapterCommentResponse): UserSearchResponse? {
    val userId = comment.userId
    val pseudo = comment.pseudo

    if (userId == null || pseudo.isNullOrBlank()) return null

    return UserSearchResponse(avatarUrl = comment.avatarUrl, id = userId, pseudo = pseudo)
}

/**
 * The threads with [transform] applied to the message [commentId], searched at both levels: reactions and thumbs know
 * the id of their message, never its root. Every other thread stays the same instance, so its row skips.
 */
private fun List<ChapterCommentResponse>.updatingComment(
    commentId: Long,
    transform: (ChapterCommentResponse) -> ChapterCommentResponse,
): List<ChapterCommentResponse> = map { thread ->
    when {
        thread.id == commentId -> transform(thread)
        thread.replies.none { it.id == commentId } -> thread
        else -> thread.copy(replies = thread.replies.map { if (it.id == commentId) transform(it) else it })
    }
}
