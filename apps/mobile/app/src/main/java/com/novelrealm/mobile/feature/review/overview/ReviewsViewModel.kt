package com.novelrealm.mobile.feature.review.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import com.novelrealm.mobile.core.data.review.ReviewRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FIRST_PAGE = 0

class ReviewsViewModel(
    private val novelId: Long,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(ReviewsUiState())
    val uiState: StateFlow<ReviewsUiState> = mutableUiState.asStateFlow()

    private var nextPage = FIRST_PAGE

    init {
        load()
    }

    fun onAction(action: ReviewsAction) {
        when (action) {
            ReviewsAction.Retry -> load()
            ReviewsAction.LoadMore -> loadMore()
            is ReviewsAction.Rate -> mutableUiState.update { it.copy(myRating = action.rating) }
            is ReviewsAction.ChangeBody -> mutableUiState.update { it.copy(myBody = action.body) }
            ReviewsAction.Save -> saveMyReview()
            ReviewsAction.Delete -> deleteMyReview()
            ReviewsAction.Back -> Unit
        }
    }

    private fun load() {
        mutableUiState.update { it.reloading() }
        nextPage = FIRST_PAGE

        viewModelScope.launch {
            val summary = async { reviewRepository.getSummary(novelId) }
            val mine = async { reviewRepository.getMyReview(novelId) }
            val firstPage = async { reviewRepository.getReviews(novelId, page = FIRST_PAGE) }

            when (val page = firstPage.await()) {
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoading = false, error = page.userMessage()) }
                is ApiResult.Success -> {
                    val myReview = mine.await().dataOrNull()
                    val loadedSummary = summary.await().dataOrNull()
                    nextPage = FIRST_PAGE + 1
                    mutableUiState.update { it.loaded(page.data, loadedSummary, myReview) }
                }
            }
        }
    }

    private fun loadMore() {
        if (!mutableUiState.value.canLoadMore) return

        mutableUiState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            when (val page = reviewRepository.getReviews(novelId, page = nextPage)) {
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoadingMore = false) }
                is ApiResult.Success -> {
                    nextPage += 1
                    mutableUiState.update { it.nextPageLoaded(page.data) }
                }
            }
        }
    }

    private fun saveMyReview() {
        val current = mutableUiState.value

        if (!current.canSave) return

        mutableUiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val body = current.myBody.trim().ifBlank { null }

            when (val result = reviewRepository.upsertMyReview(novelId, current.myRating, body)) {
                is ApiResult.Error -> mutableUiState.update { it.copy(isSaving = false, error = result.userMessage()) }
                is ApiResult.Success -> {
                    mutableUiState.update { it.copy(isSaving = false, myReview = result.data) }
                    reloadSummaryAndFirstPage()
                }
            }
        }
    }

    private fun deleteMyReview() {
        if (mutableUiState.value.myReview == null) return

        viewModelScope.launch {
            if (reviewRepository.deleteMyReview(novelId) is ApiResult.Success) {
                mutableUiState.update { it.withoutMyReview() }
                reloadSummaryAndFirstPage()
            }
        }
    }

    private suspend fun reloadSummaryAndFirstPage() = coroutineScope {
        val summary = async { reviewRepository.getSummary(novelId) }
        val firstPage = async { reviewRepository.getReviews(novelId, page = FIRST_PAGE) }

        summary.await().dataOrNull()?.let { loaded ->
            mutableUiState.update { it.copy(summary = loaded) }
        }

        firstPage.await().dataOrNull()?.let { page ->
            nextPage = FIRST_PAGE + 1
            mutableUiState.update { it.firstPageReloaded(page) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val route = createSavedStateHandle().toRoute<ReviewsRoute>()
                ReviewsViewModel(route.novelId, appContainer().reviewRepository)
            }
        }
    }
}
