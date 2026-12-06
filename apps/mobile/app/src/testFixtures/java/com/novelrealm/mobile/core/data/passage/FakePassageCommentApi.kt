package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.api.PassageCommentApi
import com.novelrealm.client.model.CommentReactionsResponse
import com.novelrealm.client.model.CommentVotesResponse
import com.novelrealm.client.model.CreatePassageCommentRequest
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.client.model.ReactToCommentRequest
import com.novelrealm.client.model.ReactorResponse
import com.novelrealm.client.model.VoteOnCommentRequest

/**
 * A [PassageCommentApi] that answers each call through its `on...` handler, which a test replaces to answer, record,
 * fail or wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakePassageCommentApi : PassageCommentApi {

    var onThread: suspend (blockIndex: Int) -> List<PassageCommentResponse> = { emptyList() }
    var onComment: suspend (CreatePassageCommentRequest) -> PassageCommentResponse =
        { throw UnsupportedOperationException() }
    var onReactToComment: suspend (Long, ReactToCommentRequest) -> CommentReactionsResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onVoteOnComment: suspend (Long, VoteOnCommentRequest) -> CommentVotesResponse =
        { _, _ -> throw UnsupportedOperationException() }
    var onCommentReactors: suspend (Long) -> List<ReactorResponse> = { emptyList() }
    var onDelete: suspend (Long) -> Unit = {}

    override suspend fun thread(chapterId: Long, block: Int): List<PassageCommentResponse> = onThread(block)

    override suspend fun comment(
        chapterId: Long,
        createPassageCommentRequest: CreatePassageCommentRequest,
    ): PassageCommentResponse = onComment(createPassageCommentRequest)

    override suspend fun reactToComment(
        annotationId: Long,
        reactToCommentRequest: ReactToCommentRequest,
    ): CommentReactionsResponse = onReactToComment(annotationId, reactToCommentRequest)

    override suspend fun commentReactors(annotationId: Long): List<ReactorResponse> = onCommentReactors(annotationId)

    override suspend fun voteOnComment(
        annotationId: Long,
        voteOnCommentRequest: VoteOnCommentRequest,
    ): CommentVotesResponse = onVoteOnComment(annotationId, voteOnCommentRequest)

    override suspend fun delete(annotationId: Long) = onDelete(annotationId)
}
