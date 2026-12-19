package com.novelrealm.mobile.core.data.review

import com.novelrealm.client.api.ReviewApi
import com.novelrealm.client.model.PageResponseReviewResponse
import com.novelrealm.client.model.ReviewResponse
import com.novelrealm.client.model.ReviewSummaryResponse
import com.novelrealm.client.model.SocialPostKind
import com.novelrealm.client.model.UpsertReviewRequest
import com.novelrealm.mobile.core.data.publication.PostChange
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

private const val PAGE_SIZE = 10

class ReviewRepository(private val reviewApi: ReviewApi, private val announce: (PostChange) -> Unit = {}) {

    suspend fun getReviews(novelId: Long, page: Int): ApiResult<PageResponseReviewResponse> =
        safeApiCall { reviewApi.list(novelId, page = page, size = PAGE_SIZE) }

    suspend fun getSummary(novelId: Long): ApiResult<ReviewSummaryResponse> = safeApiCall { reviewApi.summary(novelId) }

    /** An error with code 404 means the user has not reviewed the novel yet. */
    suspend fun getMyReview(novelId: Long): ApiResult<ReviewResponse> = safeApiCall { reviewApi.myReview(novelId) }

    suspend fun upsertMyReview(novelId: Long, rating: Int, body: String?): ApiResult<ReviewResponse> =
        safeApiCall { reviewApi.upsert(novelId, UpsertReviewRequest(rating = rating, body = body)) }

    suspend fun deleteMyReview(novelId: Long, reviewId: Long): ApiResult<Unit> =
        safeApiCall { reviewApi.deleteMine(novelId) }.also { result ->
            if (result is ApiResult.Success) announce(PostChange.Detached(SocialPostKind.REVIEW, reviewId))
        }
}
