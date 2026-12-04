package com.novelrealm.mobile.ui.quotes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.passage.QuoteDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.passage.QuoteRepository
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

    private val mutableState = MutableStateFlow(MyQuotesUiState())
    val state: StateFlow<MyQuotesUiState> = mutableState.asStateFlow()

    private var searchJob: Job? = null

    /** The page request in flight, which a reload cancels so that the answer to older criteria never lands. */
    private var pageJob: Job? = null

    init {
        load()
        refreshCounts()
    }

    fun load() {
        mutableState.update {
            it.copy(isLoading = true, isLoadingMore = false, error = null, endReached = false, nextPage = FIRST_PAGE)
        }
        val filters = mutableState.value.toFiltersDto()

        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            when (val result = quoteRepository.list(filters, FIRST_PAGE)) {
                is ApiResult.Success -> mutableState.update { it.withFirstPage(result.data) }
                is ApiResult.Error -> mutableState.update { it.copy(isLoading = false, error = result.userMessage()) }
            }
        }
    }

    fun loadMore() {
        val current = mutableState.value
        if (current.isLoading || current.isLoadingMore || current.endReached) return

        mutableState.update { it.copy(isLoadingMore = true) }
        pageJob = viewModelScope.launch {
            when (val result = quoteRepository.list(current.toFiltersDto(), current.nextPage)) {
                is ApiResult.Success -> mutableState.update { it.withNextPage(result.data) }
                is ApiResult.Error -> mutableState.update {
                    it.copy(isLoadingMore = false, actionError = result.userMessage())
                }
            }
        }
    }

    fun setSearch(search: String) {
        mutableState.update { it.copy(search = search) }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLISECONDS)
            load()
        }
    }

    fun setFilters(filters: QuoteFilters) {
        if (filters == mutableState.value.filters) return

        mutableState.update { it.copy(filters = filters) }
        load()
    }

    fun clearAll() {
        searchJob?.cancel()
        mutableState.update { it.copy(filters = QuoteFilters(), search = "") }
        load()
    }

    fun delete(quote: QuoteDto) {
        viewModelScope.launch {
            when (val result = quoteRepository.delete(quote.id)) {
                is ApiResult.Success -> {
                    mutableState.update { it.withoutQuote(quote.id) }
                    refreshCounts()
                }
                is ApiResult.Error -> mutableState.update { it.copy(actionError = result.userMessage()) }
            }
        }
    }

    /** Asks the server where the quoted block stands today: the chapter may have been rewritten since. */
    fun openPassage(quote: QuoteDto) {
        viewModelScope.launch {
            val result = quoteRepository.anchor(quote.id)
            mutableState.update { it.withAnchor(result) }
        }
    }

    fun navigationHandled() = mutableState.update { it.copy(navigateTo = null) }

    fun actionErrorShown() = mutableState.update { it.copy(actionError = null) }

    /**
     * The counts per novel are never filtered: they fill the novel list of the panel, and following the current filter
     * would hide every other novel once one is chosen, leaving no way to switch.
     */
    private fun refreshCounts() {
        viewModelScope.launch {
            val result = quoteRepository.counts()
            if (result is ApiResult.Success) mutableState.update { it.copy(counts = result.data) }
        }
    }
}
