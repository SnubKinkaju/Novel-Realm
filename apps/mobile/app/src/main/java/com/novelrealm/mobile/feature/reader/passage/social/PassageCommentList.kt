package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.CommentReactionsResponse
import com.novelrealm.client.model.CommentVotesResponse
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.client.model.UserSearchResponse

private const val MAX_THREAD_PARTICIPANTS = 8

internal fun List<PassageCommentResponse>.withReactions(
    updated: CommentReactionsResponse,
): List<PassageCommentResponse> =
    withComment(updated.commentId) { comment ->
        comment.copy(reactions = updated.reactions, myReactions = updated.myReactions)
    }

internal fun List<PassageCommentResponse>.withVotes(updated: CommentVotesResponse): List<PassageCommentResponse> =
    withComment(updated.commentId) { comment ->
        comment.copy(likes = updated.likes, dislikes = updated.dislikes, myVote = updated.myVote)
    }

/** The votes of the message [commentId], root or reply, as the server would answer them; null when it is not shown. */
internal fun List<PassageCommentResponse>.votesOf(commentId: Long): CommentVotesResponse? =
    flatMap { root -> listOf(root) + root.replies }
        .firstOrNull { it.id == commentId && !it.deleted }
        ?.let { CommentVotesResponse(commentId = it.id, dislikes = it.dislikes, likes = it.likes, myVote = it.myVote) }

/** The reaction bar only knows the id of the comment, never its root: both levels of the thread are searched. */
private fun List<PassageCommentResponse>.withComment(
    commentId: Long,
    transform: (PassageCommentResponse) -> PassageCommentResponse,
): List<PassageCommentResponse> = map { root ->
    if (root.id == commentId) {
        if (root.deleted) root else transform(root)
    } else {
        root.copy(replies = root.replies.map { reply -> if (reply.id == commentId) transform(reply) else reply })
    }
}

/** The authors of the thread, the reader excluded, offered when `@` is typed alone: no request is needed. */
internal fun List<PassageCommentResponse>.participants(): List<UserSearchResponse> =
    flatMap { comment -> listOf(comment) + comment.replies }
        .mapNotNull { comment -> comment.asMentionCandidate() }
        .distinctBy { candidate -> candidate.id }
        .take(MAX_THREAD_PARTICIPANTS)

/** The author of a comment as a mention, or `null` for the reader's own comments and those with no pseudo. */
internal fun PassageCommentResponse.asMentionCandidate(): UserSearchResponse? {
    if (mine || deleted || authorDeleted) return null

    return pseudo?.takeIf { it.isNotBlank() }?.let {
        UserSearchResponse(id = userId, pseudo = it, avatarUrl = avatarUrl)
    }
}

internal fun List<PassageCommentResponse>.withPost(created: PassageCommentResponse,
    parentId: Long?): List<PassageCommentResponse> {
    if (parentId == null) return (this + created).distinctBy { it.id }

    return map { root ->
        if (root.id == parentId || root.replies.any { it.id == parentId }) {
            root.copy(replies = (root.replies + created).distinctBy { it.id })
        } else root
    }
}

internal fun List<PassageCommentResponse>.withoutPost(id: Long): List<PassageCommentResponse> =
    mapNotNull { root ->
        when {
            root.id == id -> root.takeIf { it.replies.isNotEmpty() }?.tombstone()
            root.replies.none { it.id == id } -> root
            else -> {
                val replies = root.replies.filterNot { it.id == id }
                root.copy(replies = replies).takeUnless { root.deleted && replies.isEmpty() }
            }
        }
    }

internal fun List<PassageCommentResponse>.currentReplyTarget(target: PassageCommentResponse): PassageCommentResponse =
    flatMap { listOf(it) + it.replies }.firstOrNull { it.id == target.id } ?: target.tombstone()

internal fun PassageCommentResponse.tombstone(): PassageCommentResponse =
    copy(deleted = true, userId = 0, pseudo = null, avatarUrl = null, body = "", mine = false,
        authorDeleted = false, mentions = emptyList(), gifUrl = null, gifPreviewUrl = null,
        gifId = null, gifWidth = null, gifHeight = null, likes = 0, dislikes = 0, myVote = 0,
        reactions = emptyList(), myReactions = emptyList())
