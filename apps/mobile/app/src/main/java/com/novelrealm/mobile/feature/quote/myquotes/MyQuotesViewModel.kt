package com.novelrealm.mobile.feature.quote.myquotes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.quote.filter.QuoteFilters
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal const val SEARCH_DEBOUNCE_MILLISECONDS = 350L

/**
 * The quote collection of the reader. It is paged, so every criterion is applied by the server: a change of criterion
 * reloads the list from its first page.
 */
class MyQuotesViewModel(private val quoteRepository: QuoteRepository) : ViewModel() {

    private val mutableUiState = MutableStateFlow(MyQuotesUiState())
    val uiState: StateFlow<MyQuotesUiState> = mutableUiState.asStateFlow()

    private var searchJob: Job? = null

    /** The page request in flight, which a reload cancels so that the answer to older criteria never lands. */
    private var pageJob: Job? = null

    init {
        load()
        refreshCounts()
    }

    fun onAction(action: MyQuotesAction) {
        when (action) {
            MyQuotesAction.Retry -> load()
            MyQuotesAction.LoadMore -> loadMore()
            is MyQuotesAction.Search -> search(action.query)
            is MyQuotesAction.ChangeFilters -> changeFilters(action.filters)
            MyQuotesAction.ClearAll -> clearAll()
            is MyQuotesAction.Delete -> delete(action.quote)
            is MyQuotesAction.OpenPassage -> openPassage(action.quote)
            MyQuotesAction.NavigationHandled -> mutableUiState.update { it.copy(navigateTo = null) }
            MyQuotesAction.ActionErrorShown -> mutableUiState.update { it.copy(actionError = null) }
            MyQuotesAction.Back -> Unit
        }
    }

    private fun load() {
        mutableUiState.update {
            it.copy(isLoading = true, isLoadingMore = false, error = null, endReached = false, nextPage = FIRST_PAGE)
        }

        val filters = mutableUiState.value.toFilter()

        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            when (val result = quoteRepository.list(filters, FIRST_PAGE)) {
                is ApiResult.Success -> mutableUiState.update { it.withFirstPage(result.data) }
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoading = false, error = result.userMessage()) }
            }
        }
    }

    private fun loadMore() {
        val current = mutableUiState.value

        if (current.isLoading || current.isLoadingMore || current.endReached) return

        mutableUiState.update { it.copy(isLoadingMore = true) }
        pageJob = viewModelScope.launch {
            when (val result = quoteRepository.list(current.toFilter(), current.nextPage)) {
                is ApiResult.Success -> mutableUiState.update { it.withNextPage(result.data) }
                is ApiResult.Error -> mutableUiState.update {
                    it.copy(isLoadingMore = false, actionError = result.userMessage())
                }
            }
        }
    }

    private fun search(query: String) {
        mutableUiState.update { it.copy(search = query) }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLISECONDS)
            load()
        }
    }

    private fun changeFilters(filters: QuoteFilters) {
        if (filters == mutableUiState.value.filters) return

        mutableUiState.update { it.copy(filters = filters) }
        load()
    }

    private fun clearAll() {
        searchJob?.cancel()
        mutableUiState.update { it.copy(filters = QuoteFilters(), search = "") }
        load()
    }

    private fun delete(quote: QuoteResponse) {
        viewModelScope.launch {
            when (val result = quoteRepository.delete(quote.id)) {
                is ApiResult.Success -> {
                    mutableUiState.update { it.withoutQuote(quote.id) }
                    refreshCounts()
                }
                is ApiResult.Error -> mutableUiState.update { it.copy(actionError = result.userMessage()) }
            }
        }
    }

    private fun openPassage(quote: QuoteResponse) {
        viewModelScope.launch {
            val result = quoteRepository.anchor(quote.id)
            mutableUiState.update { it.withAnchor(result) }
        }
    }

    /**
     * The counts per novel are never filtered: they fill the novel list of the panel, and following the current filter
     * would hide every other novel once one is chosen, leaving no way to switch.
     */
    private fun refreshCounts() {
        viewModelScope.launch {
            val result = quoteRepository.counts()

            if (result is ApiResult.Success) mutableUiState.update { it.copy(counts = result.data) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { MyQuotesViewModel(appContainer().quoteRepository) }
        }
    }
}
