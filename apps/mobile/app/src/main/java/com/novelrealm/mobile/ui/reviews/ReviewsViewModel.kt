package com.novelrealm.mobile.ui.reviews

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.discussion.ReviewDto
import com.novelrealm.mobile.data.remote.dto.discussion.ReviewSummaryDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.discussion.ReviewRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FIRST_PAGE = 0

data class ReviewsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val summary: ReviewSummaryDto? = null,
    val reviews: List<ReviewDto> = emptyList(),
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val myReview: ReviewDto? = null,
    val myRating: Int = 0,
    val myBody: String = "",
    val isSaving: Boolean = false,
) {
    val canSave: Boolean get() = myRating in RatingRange && !isSaving

    val myReviewForm: MyReviewForm
        get() = MyReviewForm(rating = myRating, body = myBody, published = myReview != null, canSave = canSave)
}

class ReviewsViewModel(
    private val novelId: Long,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ReviewsUiState())
    val state: StateFlow<ReviewsUiState> = mutableState.asStateFlow()

    private var nextPage = FIRST_PAGE

    init {
        load()
    }

    fun load() {
        mutableState.update { it.copy(isLoading = true, error = null, endReached = false) }
        nextPage = FIRST_PAGE

        viewModelScope.launch {
            val summary = async { reviewRepository.getSummary(novelId) }
            val mine = async { reviewRepository.getMyReview(novelId) }
            val firstPage = async { reviewRepository.getReviews(novelId, page = FIRST_PAGE) }

            when (val page = firstPage.await()) {
                is ApiResult.Error -> mutableState.update { it.copy(isLoading = false, error = page.userMessage()) }
                is ApiResult.Success -> {
                    // A 404 means the user has not reviewed the novel yet: the form keeps what was typed.
                    val myReview = mine.await().dataOrNull()
                    val summaryData = summary.await().dataOrNull()
                    nextPage = FIRST_PAGE + 1
                    mutableState.update {
                        it.copy(
                            isLoading = false,
                            summary = summaryData,
                            myReview = myReview,
                            myRating = myReview?.rating ?: it.myRating,
                            myBody = myReview?.body ?: it.myBody,
                            reviews = page.data.content,
                            endReached = page.data.isLastPage,
                        )
                    }
                }
            }
        }
    }

    fun loadMore() {
        val current = mutableState.value
        if (current.isLoading || current.isLoadingMore || current.endReached) return

        mutableState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            when (val page = reviewRepository.getReviews(novelId, page = nextPage)) {
                is ApiResult.Error -> mutableState.update { it.copy(isLoadingMore = false) }
                is ApiResult.Success -> {
                    nextPage += 1
                    mutableState.update {
                        it.copy(
                            isLoadingMore = false,
                            reviews = it.reviews + page.data.content,
                            endReached = page.data.isLastPage,
                        )
                    }
                }
            }
        }
    }

    fun setMyRating(rating: Int) = mutableState.update { it.copy(myRating = rating) }

    fun setMyBody(body: String) = mutableState.update { it.copy(myBody = body) }

    fun saveMyReview() {
        val current = mutableState.value
        if (!current.canSave) return

        mutableState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val body = current.myBody.trim().ifBlank { null }
            when (val result = reviewRepository.upsertMyReview(novelId, current.myRating, body)) {
                is ApiResult.Error -> mutableState.update { it.copy(isSaving = false, error = result.userMessage()) }
                is ApiResult.Success -> {
                    mutableState.update { it.copy(isSaving = false, myReview = result.data) }
                    reloadSummaryAndFirstPage()
                }
            }
        }
    }

    fun deleteMyReview() {
        if (mutableState.value.myReview == null) return

        viewModelScope.launch {
            if (reviewRepository.deleteMyReview(novelId) is ApiResult.Success) {
                mutableState.update { it.copy(myReview = null, myRating = 0, myBody = "") }
                reloadSummaryAndFirstPage()
            }
        }
    }

    private suspend fun reloadSummaryAndFirstPage() = coroutineScope {
        val summary = async { reviewRepository.getSummary(novelId) }
        val firstPage = async { reviewRepository.getReviews(novelId, page = FIRST_PAGE) }

        summary.await().dataOrNull()?.let { loaded ->
            mutableState.update { it.copy(summary = loaded) }
        }
        firstPage.await().dataOrNull()?.let { page ->
            nextPage = FIRST_PAGE + 1
            mutableState.update { it.copy(reviews = page.content, endReached = page.isLastPage) }
        }
    }
}
