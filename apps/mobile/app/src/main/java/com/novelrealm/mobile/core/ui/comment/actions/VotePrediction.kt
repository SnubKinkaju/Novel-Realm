package com.novelrealm.mobile.core.ui.comment.actions

import com.novelrealm.client.model.CommentVotesResponse

/**
 * The votes as the server will count them once [value] is cast, so the thumbs answer under the finger: the same value
 * again withdraws the vote, the other one switches it, a like and a dislike being exclusive. The server's answer then
 * replaces the prediction, and the previous votes come back if the call fails.
 */
fun CommentVotesResponse.afterVote(value: Int): CommentVotesResponse {
    val next = if (myVote == value) 0 else value

    return copy(
        likes = (likes - share(myVote, LIKE) + share(next, LIKE)).coerceAtLeast(0),
        dislikes = (dislikes - share(myVote, DISLIKE) + share(next, DISLIKE)).coerceAtLeast(0),
        myVote = next,
    )
}

private const val LIKE = 1
private const val DISLIKE = -1

private fun share(vote: Int, direction: Int): Long = if (vote == direction) 1 else 0
