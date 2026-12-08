package com.novelrealm.mobile.feature.reader.reactors

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.comment.reaction.ReactorsDetails
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Who reacted to a message of the reader's discussions, loaded when the reader opens the list. */
class ReactorsViewModel(
    private val commentRepository: CommentRepository,
    private val passageRepository: PassageRepository,
) : ViewModel() {

    private val state = MutableStateFlow(ReactorsUiState())
    val uiState: StateFlow<ReactorsUiState> = state.asStateFlow()
    private var load: Job? = null

    fun onAction(action: ReactorsAction) {
        when (action) {
            is ReactorsAction.Open -> load(action.commentId, action.passage)
            ReactorsAction.Retry -> state.value.commentId?.let { load(it, state.value.passage) }
            ReactorsAction.Close -> {
                load?.cancel()
                state.value = ReactorsUiState()
            }
        }
    }

    private fun load(commentId: Long, passage: Boolean) {
        load?.cancel()
        state.value = ReactorsUiState(commentId, passage)
        load = viewModelScope.launch {
            val result = if (passage) {
                passageRepository.commentReactors(commentId)
            } else {
                commentRepository.reactors(commentId)
            }

            state.update { it.copy(details = ReactorsDetails(result.dataOrNull(), failed = result is ApiResult.Error)) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                ReactorsViewModel(container.commentRepository, container.passageRepository)
            }
        }
    }
}
