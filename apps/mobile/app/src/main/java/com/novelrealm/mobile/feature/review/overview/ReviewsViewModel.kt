package com.novelrealm.mobile.feature.review.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.PageResponseReviewResponse
import com.novelrealm.client.model.ReviewResponse
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.network.hasReason
import com.novelrealm.mobile.core.data.review.ReviewRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy.ServerUnavailable
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.di.appContainer
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FIRST_PAGE = 0
private const val DRAFT_RATING = "draft-rating"
private const val DRAFT_BODY = "draft-body"
private const val EDITOR_ROUTE = "review-editor-route"

class ReviewsViewModel(
    private val novelId: Long,
    private val reviewRepository: ReviewRepository,
    private val savedState: SavedStateHandle,
    chapterRepository: ChapterRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(ReviewsUiState(editorRoute = savedState[EDITOR_ROUTE] ?: false,
        dirty = savedState.contains(DRAFT_BODY), myBody = savedState[DRAFT_BODY] ?: "",
        myRating = savedState[DRAFT_RATING] ?: 0))
    val uiState: StateFlow<ReviewsUiState> = mutableUiState.asStateFlow()
    private var nextPage = FIRST_PAGE
    private var request: Job? = null

    init {
        viewModelScope.launch {
            chapterRepository.finishedEdition(novelId).collect { finished ->
                mutableUiState.update { it.copy(finishedLocally = finished) }
            }
        }

        load()
    }

    fun onAction(action: ReviewsAction) {
        val current = mutableUiState.value

        when (action) {
            ReviewsAction.Retry, ReviewsAction.Returned -> load()
            ReviewsAction.LoadMore -> loadMore()
            is ReviewsAction.Rate -> editDraft(action.rating, current.myBody)
            is ReviewsAction.ChangeBody -> editDraft(current.myRating, action.body)
            ReviewsAction.Save -> saveMyReview()
            ReviewsAction.Delete -> deleteMyReview()
            ReviewsAction.DiscardDraft -> {
                savedState.remove<Int>(DRAFT_RATING)
                savedState.remove<String>(DRAFT_BODY)
                mutableUiState.update { it.copy(dirty = false, myBody = it.myReview?.body.orEmpty(),
                    myRating = it.myReview?.rating ?: 0, formError = null) }
            }
            ReviewsAction.AcknowledgeSave -> mutableUiState.update { it.copy(saved = false) }
        }
    }

    private fun editDraft(rating: Int, body: String) {
        if (mutableUiState.value.isSaving) return

        savedState[DRAFT_RATING] = rating
        savedState[DRAFT_BODY] = body
        mutableUiState.update { it.copy(myRating = rating, myBody = body, dirty = true, formError = null) }
    }

    private fun load() {
        if (mutableUiState.value.isSaving) return

        request?.cancel()
        mutableUiState.update { it.reloading().copy(isLoadingMore = false) }
        request = viewModelScope.launch {
            val summary = async { reviewRepository.getSummary(novelId) }
            val mine = async { reviewRepository.getMyReview(novelId) }
            val page = readShown()
            val personal = mine.await()
            val aggregate = summary.await()
            val error = (page as? ApiResult.Error) ?: (
                personal as? ApiResult.Error)?.takeUnless { it.hasReason("REVIEW_NOT_FOUND", HTTP_NOT_FOUND) }

            if (page is ApiResult.Success && error == null) {
                nextPage = page.data.page + 1
                mutableUiState.update { it.loaded(page.data, aggregate.dataOrNull(), personal.dataOrNull()) }
            } else if (error != null) {
                mutableUiState.update { it.copy(isLoading = false, error = error.toUiText(ServerUnavailable),
                    connectionFailed = error.isConnectionFailure) }
            }
        }
    }

    private fun loadMore() {
        if (!mutableUiState.value.canLoadMore || request?.isActive == true) return

        mutableUiState.update { it.copy(isLoadingMore = true, pageError = null) }
        request = viewModelScope.launch {
            when (val page = reviewRepository.getReviews(novelId, page = nextPage)) {
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoadingMore = false,
                    pageError = page.toUiText(ServerUnavailable)) }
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

        startWrite()
        viewModelScope.launch {
            val body = current.myBody.trim().ifBlank { null }

            when (val result = reviewRepository.upsertMyReview(novelId, current.myRating, body)) {
                is ApiResult.Error -> failWrite(result)
                is ApiResult.Success -> {
                    mutableUiState.update { it.copy(myReview = result.data,
                        myBody = result.data.body.orEmpty(), dirty = false) }
                    finishWrite()
                }
            }
        }
    }

    private fun deleteMyReview() {
        val current = mutableUiState.value

        if (current.myReview == null || current.isSaving) return

        startWrite()
        viewModelScope.launch {
            when (val result = reviewRepository.deleteMyReview(novelId, current.myReview.id)) {
                is ApiResult.Error -> failWrite(result)
                is ApiResult.Success -> {
                    val review = current.myReview
                    savedState[DRAFT_RATING] = review.rating
                    savedState[DRAFT_BODY] = review.body.orEmpty()
                    mutableUiState.update { it.withoutMyReview(review) }
                    finishWrite(keepDraft = true)
                }
            }
        }
    }

    private fun startWrite() {
        request?.cancel()
        mutableUiState.update { it.copy(isSaving = true, isLoadingMore = false, formError = null) }
    }

    private fun failWrite(error: ApiResult.Error) {
        mutableUiState.update { it.copy(isSaving = false, formError = error.toUiText(ServerUnavailable)) }
    }

    private suspend fun finishWrite(keepDraft: Boolean = false) = coroutineScope {
        if (!keepDraft) {
            savedState.remove<Int>(DRAFT_RATING)
            savedState.remove<String>(DRAFT_BODY)
        }

        val summary = async { reviewRepository.getSummary(novelId) }
        val page = readShown()
        val aggregate = summary.await()

        if (page is ApiResult.Success) nextPage = page.data.page + 1

        mutableUiState.update { state ->
            val fresh = page.dataOrNull()?.let { state.firstPageReloaded(it) } ?: state
            fresh.copy(summary = aggregate.dataOrNull() ?: state.summary, isSaving = false, saved = true)
        }
    }

    /**
     * Reads again every page the list holds, at least the first, as one page: a return or a write keeps the place of
     * a reader far down the list.
     */
    private suspend fun readShown(): ApiResult<PageResponseReviewResponse> {
        val reviews = mutableListOf<ReviewResponse>()
        var index = FIRST_PAGE

        while (true) {
            val page = when (val result = reviewRepository.getReviews(novelId, page = index)) {
                is ApiResult.Error -> return result
                is ApiResult.Success -> result.data
            }

            reviews += page.content
            index += 1

            if (index >= nextPage || page.isLastPage) {
                return ApiResult.Success(page.copy(content = reviews.distinctBy { it.id }))
            }
        }
    }

    companion object {
        val Factory = factory()

        fun factory(id: Long? = null): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val handle = createSavedStateHandle()
                val route = if (id == null) handle.toRoute<ReviewsRoute>() else ReviewsRoute(id)
                handle[EDITOR_ROUTE] = route.edit

                val container = appContainer()

                ReviewsViewModel(route.novelId, container.reviewRepository, handle,
                    container.database.chapterRepository)
            }
        }
    }
}
