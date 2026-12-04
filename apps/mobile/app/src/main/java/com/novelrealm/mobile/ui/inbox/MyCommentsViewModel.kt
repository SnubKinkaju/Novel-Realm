package com.novelrealm.mobile.ui.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.discussion.MyCommentDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.data.repository.discussion.CommentRepository
import com.novelrealm.mobile.data.repository.passage.PassageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [actionError] is the failure of a deletion, shown over the list without replacing it. */
data class MyCommentsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val comments: List<MyCommentDto> = emptyList(),
    val total: Long = 0,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val actionError: String? = null,
)

/** A comment and a passage comment may share an id: they live in two tables of the server. */
internal val MyCommentDto.feedKey: String get() = "$kind-$id"

/**
 * Every comment of the user, chapter and passage alike, as the server merges and sorts them. A comment is deleted by
 * the route of its kind: a passage comment is gone for good, a chapter comment becomes a tombstone, and either way it
 * leaves this list.
 */
class MyCommentsViewModel(
    private val userRepository: UserRepository,
    private val commentRepository: CommentRepository,
    private val passageRepository: PassageRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MyCommentsUiState())
    val state: StateFlow<MyCommentsUiState> = _state.asStateFlow()

    private var nextPage = 0
    private var opened = false

    /** Loads the feed the first time its tab opens: nobody may ever look at it, so it is not asked for before. */
    fun open() {
        if (opened) return
        opened = true
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = true, error = null, endReached = false) }
        nextPage = 0
        viewModelScope.launch {
            when (val page = userRepository.getMyComments(page = 0)) {
                is ApiResult.Success -> {
                    nextPage = 1
                    _state.update {
                        it.copy(
                            isLoading = false,
                            comments = page.data.content,
                            total = page.data.totalElements,
                            endReached = page.data.isLastPage,
                        )
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = page.userMessage()) }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoading || current.isLoadingMore || current.endReached) return
        _state.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            when (val page = userRepository.getMyComments(page = nextPage)) {
                is ApiResult.Success -> {
                    nextPage += 1
                    _state.update {
                        it.copy(
                            isLoadingMore = false,
                            comments = (it.comments + page.data.content).distinctBy { comment -> comment.feedKey },
                            endReached = page.data.isLastPage,
                        )
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun delete(comment: MyCommentDto) {
        viewModelScope.launch {
            val result = if (comment.isPassage) {
                passageRepository.delete(comment.id)
            } else {
                commentRepository.delete(comment.id)
            }
            when (result) {
                is ApiResult.Success -> _state.update { state ->
                    state.copy(
                        comments = state.comments.filterNot { it.feedKey == comment.feedKey },
                        total = (state.total - 1).coerceAtLeast(0),
                        actionError = null,
                    )
                }
                is ApiResult.Error -> _state.update { it.copy(actionError = result.userMessage()) }
            }
        }
    }

    fun actionErrorShown() {
        _state.update { it.copy(actionError = null) }
    }
}
