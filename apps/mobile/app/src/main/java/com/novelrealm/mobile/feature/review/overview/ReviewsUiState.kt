package com.novelrealm.mobile.feature.review.overview

import com.novelrealm.client.model.PageResponseReviewResponse
import com.novelrealm.client.model.ReviewResponse
import com.novelrealm.client.model.ReviewSummaryResponse
import com.novelrealm.mobile.feature.review.rating.RatingRange

data class ReviewsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val summary: ReviewSummaryResponse? = null,
    val reviews: List<ReviewResponse> = emptyList(),
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val myReview: ReviewResponse? = null,
    val myRating: Int = 0,
    val myBody: String = "",
    val isSaving: Boolean = false,
) {
    val canSave: Boolean get() = myRating in RatingRange && !isSaving

    val canLoadMore: Boolean get() = !isLoading && !isLoadingMore && !endReached

    val myReviewForm: MyReviewForm
        get() = MyReviewForm(rating = myRating, body = myBody, published = myReview != null, canSave = canSave)
}

internal fun ReviewsUiState.reloading(): ReviewsUiState = copy(isLoading = true, error = null, endReached = false)

/** Without a review of the user, which a 404 means, the form keeps what was typed. */
internal fun ReviewsUiState.loaded(
    firstPage: PageResponseReviewResponse,
    summary: ReviewSummaryResponse?,
    myReview: ReviewResponse?,
): ReviewsUiState = copy(
    isLoading = false,
    summary = summary,
    myReview = myReview,
    myRating = myReview?.rating ?: myRating,
    myBody = myReview?.body ?: myBody,
    reviews = firstPage.content,
    endReached = firstPage.isLastPage,
)

internal fun ReviewsUiState.nextPageLoaded(page: PageResponseReviewResponse): ReviewsUiState =
    copy(isLoadingMore = false, reviews = reviews + page.content, endReached = page.isLastPage)

internal fun ReviewsUiState.firstPageReloaded(page: PageResponseReviewResponse): ReviewsUiState =
    copy(reviews = page.content, endReached = page.isLastPage)

internal fun ReviewsUiState.withoutMyReview(): ReviewsUiState = copy(myReview = null, myRating = 0, myBody = "")

private val PageResponseReviewResponse.isLastPage: Boolean get() = page >= totalPages - 1
