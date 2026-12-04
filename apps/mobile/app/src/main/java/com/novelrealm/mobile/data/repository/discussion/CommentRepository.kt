package com.novelrealm.mobile.data.repository.discussion

import com.novelrealm.mobile.data.remote.api.discussion.CommentApi
import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.discussion.CreateCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReactToCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.UpdateCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.VoteRequestDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

private const val MOST_RECENT_FIRST = "recent"

class CommentRepository(private val commentApi: CommentApi) {

    suspend fun getComments(chapterId: Long, page: Int, size: Int): ApiResult<PageDto<ChapterCommentDto>> =
        safeApiCall { commentApi.getComments(chapterId, sort = MOST_RECENT_FIRST, page = page, size = size) }

    suspend fun getCount(chapterId: Long): ApiResult<Long> = safeApiCall { commentApi.getCount(chapterId).count }

    suspend fun getCountsByNovel(novelId: Long): ApiResult<Map<Long, Long>> =
        safeApiCall { commentApi.getCountsByNovel(novelId).byChapterId() }

    suspend fun create(chapterId: Long, request: CreateCommentRequestDto): ApiResult<ChapterCommentDto> =
        safeApiCall { commentApi.create(chapterId, request) }

    suspend fun update(commentId: Long, body: String): ApiResult<ChapterCommentDto> =
        safeApiCall { commentApi.update(commentId, UpdateCommentRequestDto(body)) }

    suspend fun react(commentId: Long, emoji: String): ApiResult<CommentReactionsDto> =
        safeApiCall { commentApi.react(commentId, ReactToCommentRequestDto(emoji)) }

    suspend fun vote(commentId: Long, value: Int): ApiResult<CommentVotesDto> =
        safeApiCall { commentApi.vote(commentId, VoteRequestDto(value)) }

    suspend fun delete(commentId: Long): ApiResult<Unit> = safeApiCall { commentApi.delete(commentId) }

    private fun Map<String, Long>.byChapterId(): Map<Long, Long> =
        mapNotNull { (chapterId, count) -> chapterId.toLongOrNull()?.let { it to count } }.toMap()
}
