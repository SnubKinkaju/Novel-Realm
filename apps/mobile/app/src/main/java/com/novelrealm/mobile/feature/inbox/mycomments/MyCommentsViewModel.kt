package com.novelrealm.mobile.feature.inbox.mycomments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.MyCommentResponse
import com.novelrealm.mobile.core.data.activity.MyCommentRepository
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Every comment of the user, chapter and passage alike, as the server merges and sorts them. A comment is deleted by
 * the route of its kind: a passage comment is gone for good, a chapter comment becomes a tombstone, and either way it
 * leaves this list. The feed loads when the ViewModel is created, that is when its panel is first shown.
 */
class MyCommentsViewModel(
    private val myCommentRepository: MyCommentRepository,
    private val commentRepository: CommentRepository,
    private val passageRepository: PassageRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(MyCommentsUiState())
    val uiState: StateFlow<MyCommentsUiState> = mutableUiState.asStateFlow()

    private var nextPage = 0

    init {
        load()
    }

    fun onAction(action: MyCommentsAction) {
        when (action) {
            MyCommentsAction.Retry -> load()
            MyCommentsAction.LoadMore -> loadMore()
            is MyCommentsAction.Delete -> delete(action.comment)
            MyCommentsAction.ActionErrorShown -> mutableUiState.update { it.copy(actionError = null) }
            is MyCommentsAction.Open -> Unit
        }
    }

    private fun load() {
        mutableUiState.update { it.copy(isLoading = true, error = null, endReached = false) }
        nextPage = 0
        viewModelScope.launch {
            when (val page = myCommentRepository.list(page = 0)) {
                is ApiResult.Success -> {
                    nextPage = 1
                    mutableUiState.update { it.firstPageLoaded(page.data) }
                }
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoading = false, error = page.userMessage()) }
            }
        }
    }

    private fun loadMore() {
        if (!mutableUiState.value.canLoadMore) return
        mutableUiState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            when (val page = myCommentRepository.list(page = nextPage)) {
                is ApiResult.Success -> {
                    nextPage += 1
                    mutableUiState.update { it.nextPageLoaded(page.data) }
                }
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    private fun delete(comment: MyCommentResponse) {
        viewModelScope.launch {
            val result = if (comment.isPassage) {
                passageRepository.delete(comment.id)
            } else {
                commentRepository.delete(comment.id)
            }

            when (result) {
                is ApiResult.Success -> mutableUiState.update { it.without(comment) }
                is ApiResult.Error -> mutableUiState.update { it.copy(actionError = result.userMessage()) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                MyCommentsViewModel(
                    myCommentRepository = container.myCommentRepository,
                    commentRepository = container.commentRepository,
                    passageRepository = container.passageRepository,
                )
            }
        }
    }
}
