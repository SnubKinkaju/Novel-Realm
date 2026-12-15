package com.novelrealm.mobile.feature.explore.lookup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.catalog.NovelFilter
import com.novelrealm.mobile.core.data.catalog.SearchRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val BY_POPULARITY = "popularity"

/**
 * The genre lookup of the novel page: the novels the members use, from the server, for a term or a genre. It stays on
 * the server, as the share and composer pickers, while Explorer reads the sites.
 */
class NovelLookupViewModel(private val searchRepository: SearchRepository, saved: SavedStateHandle) : ViewModel() {
    private val filter = saved.toRoute<NovelLookupRoute>().filter()
    private val state = MutableStateFlow(NovelLookupUiState())
    val uiState: StateFlow<NovelLookupUiState> = state.asStateFlow()
    private var request: Job? = null

    init {
        load(first = true)
    }

    fun onAction(action: NovelLookupAction) {
        when (action) {
            NovelLookupAction.LoadMore -> if (state.value.canLoadNextPage) load(first = false)
            NovelLookupAction.Retry -> load(first = true)
        }
    }

    private fun load(first: Boolean) {
        request?.cancel()
        state.update {
            if (first) NovelLookupUiState() else it.copy(isLoadingMore = true, pageError = null)
        }

        val page = if (first) 0 else state.value.nextPage

        request = viewModelScope.launch {
            when (val result = searchRepository.novels(filter, page)) {
                is ApiResult.Success -> state.update { it.withPage(result.data, first) }
                is ApiResult.Error -> state.update { it.withFailure(result, first) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { NovelLookupViewModel(appContainer().searchRepository, createSavedStateHandle()) }
        }
    }
}

/** A genre lists its novels by popularity, most popular first; a term searches the titles and the authors. */
private fun NovelLookupRoute.filter(): NovelFilter = when (val genre = genreId) {
    null -> NovelFilter(query = term.trim(), sort = BY_POPULARITY)
    else -> NovelFilter(query = "", genres = setOf(genre), sort = BY_POPULARITY, ascending = false)
}
