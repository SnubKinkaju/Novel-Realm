package com.novelrealm.mobile.data.repository.passage

import com.novelrealm.mobile.data.remote.api.passage.PassageApi
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReactToCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.VoteRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.ChapterActivityDto
import com.novelrealm.mobile.data.remote.dto.passage.CreatePassageCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageReactionDto
import com.novelrealm.mobile.data.remote.dto.passage.ReactToPassageRequestDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class PassageRepository(private val passageApi: PassageApi) {

    suspend fun activity(chapterId: Long): ApiResult<ChapterActivityDto> =
        safeApiCall { passageApi.activity(chapterId) }

    suspend fun thread(chapterId: Long, blockIndex: Int): ApiResult<List<PassageCommentDto>> =
        safeApiCall { passageApi.thread(chapterId, blockIndex) }

    suspend fun comment(chapterId: Long, request: CreatePassageCommentRequestDto): ApiResult<PassageCommentDto> =
        safeApiCall { passageApi.comment(chapterId, request) }

    suspend fun react(chapterId: Long, blockIndex: Int, emoji: String): ApiResult<PassageReactionDto> =
        safeApiCall { passageApi.react(chapterId, ReactToPassageRequestDto(blockIndex, emoji)) }

    suspend fun reactToComment(annotationId: Long, emoji: String): ApiResult<CommentReactionsDto> =
        safeApiCall { passageApi.reactToComment(annotationId, ReactToCommentRequestDto(emoji)) }

    suspend fun voteComment(annotationId: Long, value: Int): ApiResult<CommentVotesDto> =
        safeApiCall { passageApi.voteComment(annotationId, VoteRequestDto(value)) }

    suspend fun delete(annotationId: Long): ApiResult<Unit> = safeApiCall { passageApi.delete(annotationId) }

    companion object {
        /** Must stay equal to the API's `MAX_BODY_LENGTH` of a passage comment. */
        const val MAX_BODY_LENGTH = 1_000
    }
}
