package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.api.ChapterCommentFeedbackApi
import com.novelrealm.client.model.CommentReactionsResponse
import com.novelrealm.client.model.CommentVotesResponse
import com.novelrealm.client.model.ReactToCommentRequest
import com.novelrealm.client.model.ReactorResponse
import com.novelrealm.client.model.VoteOnCommentRequest

/**
 * A [ChapterCommentFeedbackApi] that answers each call through its `on...` handler, which a test replaces to answer,
 * record or fail. A call no test set up fails when it has no empty answer.
 */
class FakeChapterCommentFeedbackApi : ChapterCommentFeedbackApi {

    var onReact: suspend (Long, ReactToCommentRequest) -> CommentReactionsResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onVote: suspend (Long, VoteOnCommentRequest) -> CommentVotesResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onReactors: suspend (Long) -> List<ReactorResponse> = { emptyList() }

    override suspend fun react(
        commentId: Long,
        reactToCommentRequest: ReactToCommentRequest,
    ): CommentReactionsResponse = onReact(commentId, reactToCommentRequest)

    override suspend fun reactors(commentId: Long): List<ReactorResponse> = onReactors(commentId)

    override suspend fun vote(commentId: Long, voteOnCommentRequest: VoteOnCommentRequest): CommentVotesResponse =
        onVote(commentId, voteOnCommentRequest)
}
