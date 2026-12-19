package com.novelrealm.mobile.feature.review.overview

import com.novelrealm.client.model.PageResponseReviewResponse
import com.novelrealm.client.model.ReviewResponse
import com.novelrealm.client.model.ReviewSummaryResponse
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.feature.review.rating.RatingRange

data class ReviewsUiState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val summary: ReviewSummaryResponse? = null,
    val reviews: List<ReviewResponse> = emptyList(),
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val myReview: ReviewResponse? = null,
    val myRating: Int = 0,
    val myBody: String = "",
    val isSaving: Boolean = false,
    val formError: UiText? = null,
    val pageError: UiText? = null,
    val hasLoaded: Boolean = false,
    val dirty: Boolean = false,
    val saved: Boolean = false,
    val connectionFailed: Boolean = false,
    val editorRoute: Boolean = false,
    val totalReviews: Long = 0,
    val finishedLocally: Boolean = false,
) {
    val showReviewText get() = finishedLocally || summary?.reviewTextVisible == true
    val canSave get() = myRating in RatingRange && myBody.trim().length <= REVIEW_LENGTH && !isSaving
    val canLoadMore get() = hasLoaded && !isLoading && !isLoadingMore && !isSaving && !endReached && error == null

    val myReviewForm get() = MyReviewForm(myRating, myBody, myReview != null, canSave)
}

internal fun ReviewsUiState.reloading() = copy(isLoading = !hasLoaded, error = null, pageError = null)

internal fun ReviewsUiState.loaded(firstPage: PageResponseReviewResponse, summary: ReviewSummaryResponse?,
    mine: ReviewResponse?) = copy(
    isLoading = false, hasLoaded = true, summary = summary, myReview = mine, connectionFailed = false,
    myRating = if (dirty) myRating else mine?.rating ?: 0,
    myBody = if (dirty) myBody else mine?.body.orEmpty(),
    reviews = firstPage.content, totalReviews = firstPage.totalElements, endReached = firstPage.isLastPage,
)

internal fun ReviewsUiState.nextPageLoaded(page: PageResponseReviewResponse) =
    copy(isLoadingMore = false, totalReviews = page.totalElements,
        reviews = (reviews + page.content).distinctBy { it.id },
        endReached = page.isLastPage)

internal fun ReviewsUiState.firstPageReloaded(page: PageResponseReviewResponse) =
    copy(reviews = page.content, totalReviews = page.totalElements, endReached = page.isLastPage, pageError = null)

internal fun ReviewsUiState.withoutMyReview(review: ReviewResponse) = copy(
    myReview = null, myRating = review.rating, myBody = review.body.orEmpty(), dirty = true,
    reviews = reviews.filterNot { it.id == review.id }, totalReviews = (totalReviews - 1).coerceAtLeast(0),
    summary = null,
)

internal val PageResponseReviewResponse.isLastPage get() = page >= totalPages - 1

data class MyReviewForm(val rating: Int, val body: String, val published: Boolean, val canSave: Boolean)
