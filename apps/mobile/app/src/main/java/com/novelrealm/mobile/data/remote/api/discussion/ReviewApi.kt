package com.novelrealm.mobile.data.remote.api.discussion

import com.novelrealm.mobile.data.remote.dto.discussion.ReviewDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReviewSummaryDto
import com.novelrealm.mobile.data.remote.dto.discussion.UpsertReviewRequestDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ReviewApi {

    @GET("api/novels/{novelId}/reviews")
    suspend fun getReviews(
        @Path("novelId") novelId: Long,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = PAGE_SIZE,
    ): PageDto<ReviewDto>

    @GET("api/novels/{novelId}/reviews/summary")
    suspend fun getSummary(@Path("novelId") novelId: Long): ReviewSummaryDto

    @GET("api/novels/{novelId}/reviews/me")
    suspend fun getMyReview(@Path("novelId") novelId: Long): ReviewDto

    @PUT("api/novels/{novelId}/reviews")
    suspend fun upsert(
        @Path("novelId") novelId: Long,
        @Body body: UpsertReviewRequestDto,
    ): ReviewDto

    @DELETE("api/novels/{novelId}/reviews/me")
    suspend fun deleteMine(@Path("novelId") novelId: Long)

    companion object {
        const val PAGE_SIZE = 10
    }
}
