package com.novelrealm.mobile.data.repository.discussion

import com.novelrealm.mobile.data.remote.api.discussion.ReviewApi
import com.novelrealm.mobile.data.remote.dto.discussion.ReviewDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReviewSummaryDto
import com.novelrealm.mobile.data.remote.dto.discussion.UpsertReviewRequestDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class ReviewRepository(private val reviewApi: ReviewApi) {

    suspend fun getReviews(novelId: Long, page: Int): ApiResult<PageDto<ReviewDto>> =
        safeApiCall { reviewApi.getReviews(novelId, page = page) }

    suspend fun getSummary(novelId: Long): ApiResult<ReviewSummaryDto> = safeApiCall { reviewApi.getSummary(novelId) }

    /** An error with code 404 means the user has not reviewed the novel yet. */
    suspend fun getMyReview(novelId: Long): ApiResult<ReviewDto> = safeApiCall { reviewApi.getMyReview(novelId) }

    suspend fun upsertMyReview(novelId: Long, rating: Int, body: String?): ApiResult<ReviewDto> =
        safeApiCall { reviewApi.upsert(novelId, UpsertReviewRequestDto(rating = rating, body = body)) }

    suspend fun deleteMyReview(novelId: Long): ApiResult<Unit> = safeApiCall { reviewApi.deleteMine(novelId) }
}
