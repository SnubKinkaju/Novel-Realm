package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.api.PassageActivityApi
import com.novelrealm.client.api.PassageCommentApi
import com.novelrealm.client.model.ChapterActivityResponse
import com.novelrealm.client.model.CommentReactionsResponse
import com.novelrealm.client.model.CommentVotesResponse
import com.novelrealm.client.model.CreatePassageCommentRequest
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.client.model.PassageReactionResponse
import com.novelrealm.client.model.ReactToCommentRequest
import com.novelrealm.client.model.ReactToPassageRequest
import com.novelrealm.client.model.ReactorResponse
import com.novelrealm.client.model.VoteOnCommentRequest
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/**
 * The reactions and comments attached to a passage (a block) of a chapter. The activity of every block comes in one
 * call, a chapter often having fifty paragraphs scrolled past in one gesture; a thread loads only when it is opened.
 */
class PassageRepository(
    private val passageActivityApi: PassageActivityApi,
    private val passageCommentApi: PassageCommentApi,
) {

    /** The activity of the last chapters, which the reader opens with and the panel of the text then takes. */
    val activities = PassageActivityMemory { chapterId -> safeApiCall { passageActivityApi.activity(chapterId) } }

    /** Always a new request, which [activities] then holds. */
    suspend fun activity(chapterId: Long): ApiResult<ChapterActivityResponse> = activities.fetch(chapterId)

    suspend fun thread(chapterId: Long, blockIndex: Int): ApiResult<List<PassageCommentResponse>> =
        safeApiCall { passageCommentApi.thread(chapterId, blockIndex) }

    suspend fun comment(chapterId: Long, request: CreatePassageCommentRequest): ApiResult<PassageCommentResponse> =
        safeApiCall { passageCommentApi.comment(chapterId, request) }

    /** Adds or removes the emoji on the block: the server decides which from the current state. */
    suspend fun react(chapterId: Long, blockIndex: Int, emoji: String): ApiResult<PassageReactionResponse> =
        safeApiCall { passageActivityApi.react(chapterId, ReactToPassageRequest(blockIndex, emoji)) }

    suspend fun reactToComment(annotationId: Long, emoji: String): ApiResult<CommentReactionsResponse> =
        safeApiCall { passageCommentApi.reactToComment(annotationId, ReactToCommentRequest(emoji)) }

    /** Who put which emoji on the comment of a passage, newest first. */
    suspend fun commentReactors(annotationId: Long): ApiResult<List<ReactorResponse>> =
        safeApiCall { passageCommentApi.commentReactors(annotationId) }

    suspend fun voteComment(annotationId: Long, value: Int): ApiResult<CommentVotesResponse> =
        safeApiCall { passageCommentApi.voteOnComment(annotationId, VoteOnCommentRequest(value)) }

    suspend fun delete(annotationId: Long): ApiResult<Unit> = safeApiCall { passageCommentApi.delete(annotationId) }

    companion object {
        /** Must stay equal to the API's `MAX_BODY_LENGTH` of a passage comment. */
        const val MAX_BODY_LENGTH = 1_000
    }
}
