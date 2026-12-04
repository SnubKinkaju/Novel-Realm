package com.novelrealm.mobile.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.library.HistoryEntryDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.library.HistoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val entries: List<HistoryEntryDto> = emptyList(),
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
)

class HistoryViewModel(private val historyRepository: HistoryRepository) : ViewModel() {

    private val mutableState = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = mutableState.asStateFlow()

    private var nextPage = 0

    /** The entries already shown stay on screen while they reload. */
    fun refresh() {
        nextPage = 0
        mutableState.update { it.copy(isLoading = it.entries.isEmpty(), error = null, endReached = false) }
        viewModelScope.launch {
            when (val result = historyRepository.getHistory(page = 0)) {
                is ApiResult.Success -> {
                    nextPage = 1
                    mutableState.update {
                        it.copy(isLoading = false, entries = result.data.content, endReached = result.data.isLastPage)
                    }
                }
                is ApiResult.Error -> mutableState.update { it.copy(isLoading = false, error = result.userMessage()) }
            }
        }
    }

    fun loadMore() {
        val current = state.value
        if (current.isLoading || current.isLoadingMore || current.endReached) return
        mutableState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            when (val result = historyRepository.getHistory(page = nextPage)) {
                is ApiResult.Success -> {
                    nextPage += 1
                    mutableState.update {
                        it.copy(
                            isLoadingMore = false,
                            entries = it.entries + result.data.content,
                            endReached = result.data.isLastPage,
                        )
                    }
                }
                is ApiResult.Error -> mutableState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            if (historyRepository.clearAll() is ApiResult.Success) {
                mutableState.update { it.copy(entries = emptyList(), endReached = true) }
            }
        }
    }

    fun clearNovel(novelId: Long) {
        viewModelScope.launch {
            if (historyRepository.clearNovel(novelId) is ApiResult.Success) {
                mutableState.update { state -> state.copy(entries = state.entries.filterNot { it.novelId == novelId }) }
            }
        }
    }
}
