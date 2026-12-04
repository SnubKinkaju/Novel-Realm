package com.novelrealm.mobile.data.remote.api.passage

import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReactToCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.discussion.VoteRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.ChapterActivityDto
import com.novelrealm.mobile.data.remote.dto.passage.CreatePassageCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageReactionDto
import com.novelrealm.mobile.data.remote.dto.passage.ReactToPassageRequestDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** The reactions and comments attached to a passage (a block) of a chapter. */
interface PassageApi {

    /**
     * The activity of every block of the chapter in one call: a chapter often has fifty paragraphs scrolled past in one
     * gesture, so a call per block is out of the question. The threads themselves load only when one is opened.
     */
    @GET("api/chapters/{chapterId}/activity")
    suspend fun activity(@Path("chapterId") chapterId: Long): ChapterActivityDto

    @GET("api/chapters/{chapterId}/passages/{block}/comments")
    suspend fun thread(
        @Path("chapterId") chapterId: Long,
        @Path("block") blockIndex: Int,
    ): List<PassageCommentDto>

    @POST("api/chapters/{chapterId}/passages/comments")
    suspend fun comment(
        @Path("chapterId") chapterId: Long,
        @Body body: CreatePassageCommentRequestDto,
    ): PassageCommentDto

    /** Adds or removes the emoji on the block: the server decides which from the current state. */
    @PUT("api/chapters/{chapterId}/passages/reactions")
    suspend fun react(
        @Path("chapterId") chapterId: Long,
        @Body body: ReactToPassageRequestDto,
    ): PassageReactionDto

    /** Adds or removes the emoji on a comment of a passage, not on the block: see [react]. */
    @PUT("api/passages/comments/{annotationId}/reactions")
    suspend fun reactToComment(
        @Path("annotationId") annotationId: Long,
        @Body body: ReactToCommentRequestDto,
    ): CommentReactionsDto

    @PUT("api/passages/comments/{annotationId}/vote")
    suspend fun voteComment(
        @Path("annotationId") annotationId: Long,
        @Body body: VoteRequestDto,
    ): CommentVotesDto

    @DELETE("api/passages/annotations/{annotationId}")
    suspend fun delete(@Path("annotationId") annotationId: Long)
}
