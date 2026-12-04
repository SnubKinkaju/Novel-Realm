package com.novelrealm.mobile.data.remote.api.discussion

import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentCountDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.discussion.CreateCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReactToCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.UpdateCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.VoteRequestDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface CommentApi {

    /** The threads of a chapter, replies included. */
    @GET("api/chapters/{chapterId}/comments")
    suspend fun getComments(
        @Path("chapterId") chapterId: Long,
        @Query("sort") sort: String,
        @Query("page") page: Int,
        @Query("size") size: Int,
    ): PageDto<ChapterCommentDto>

    @GET("api/chapters/{chapterId}/comments/count")
    suspend fun getCount(@Path("chapterId") chapterId: Long): CommentCountDto

    /**
     * The number of comments of each chapter of a novel, in one call. The keys are chapter ids written as text, JSON
     * having no numeric keys, and a chapter without comments is absent.
     */
    @GET("api/novels/{novelId}/comment-counts")
    suspend fun getCountsByNovel(@Path("novelId") novelId: Long): Map<String, Long>

    @POST("api/chapters/{chapterId}/comments")
    suspend fun create(
        @Path("chapterId") chapterId: Long,
        @Body body: CreateCommentRequestDto,
    ): ChapterCommentDto

    @PATCH("api/comments/{commentId}")
    suspend fun update(
        @Path("commentId") commentId: Long,
        @Body body: UpdateCommentRequestDto,
    ): ChapterCommentDto

    /** Adds or removes the emoji: the server decides which from the current state. */
    @PUT("api/comments/{commentId}/reactions")
    suspend fun react(
        @Path("commentId") commentId: Long,
        @Body body: ReactToCommentRequestDto,
    ): CommentReactionsDto

    /** Casts, switches or withdraws the vote: the server decides which from the current state. */
    @PUT("api/comments/{commentId}/vote")
    suspend fun vote(
        @Path("commentId") commentId: Long,
        @Body body: VoteRequestDto,
    ): CommentVotesDto

    @DELETE("api/comments/{commentId}")
    suspend fun delete(@Path("commentId") commentId: Long)
}
