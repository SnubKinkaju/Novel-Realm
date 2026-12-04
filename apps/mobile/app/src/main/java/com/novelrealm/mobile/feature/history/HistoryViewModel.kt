package com.novelrealm.mobile.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HistoryViewModel(private val historyRepository: HistoryRepository) : ViewModel() {

    private val mutableUiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = mutableUiState.asStateFlow()

    private var nextPage = 0

    fun onAction(action: HistoryAction) {
        when (action) {
            HistoryAction.Refresh -> refresh()
            HistoryAction.LoadMore -> loadMore()
            HistoryAction.ClearAll -> clearAll()
            is HistoryAction.ClearNovel -> clearNovel(action.novelId)
            is HistoryAction.OpenReader -> Unit
        }
    }

    private fun refresh() {
        nextPage = 0
        mutableUiState.update { it.reloading() }
        viewModelScope.launch {
            when (val result = historyRepository.getHistory(page = 0)) {
                is ApiResult.Success -> {
                    nextPage = 1
                    mutableUiState.update { it.firstPageLoaded(result.data) }
                }
                is ApiResult.Error -> mutableUiState.update { it.failed(result.userMessage()) }
            }
        }
    }

    private fun loadMore() {
        if (!mutableUiState.value.canLoadMore) return
        mutableUiState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            when (val result = historyRepository.getHistory(page = nextPage)) {
                is ApiResult.Success -> {
                    nextPage += 1
                    mutableUiState.update { it.nextPageLoaded(result.data) }
                }
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    private fun clearAll() {
        viewModelScope.launch {
            if (historyRepository.clearAll() is ApiResult.Success) mutableUiState.update { it.cleared() }
        }
    }

    private fun clearNovel(novelId: Long) {
        viewModelScope.launch {
            if (historyRepository.clearNovel(novelId) is ApiResult.Success) {
                mutableUiState.update { it.withoutNovel(novelId) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { HistoryViewModel(appContainer().historyRepository) }
        }
    }
}
