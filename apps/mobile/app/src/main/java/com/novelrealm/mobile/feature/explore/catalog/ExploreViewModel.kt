package com.novelrealm.mobile.feature.explore.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.core.data.catalog.FollowedNovelsStore
import com.novelrealm.mobile.core.data.catalog.NovelFilter
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.explore.filters.ExploreFilter
import com.novelrealm.mobile.feature.explore.filters.ExploreSort
import com.novelrealm.mobile.feature.explore.filters.ExploreStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal const val SEARCH_DEBOUNCE_MILLIS = 350L

class ExploreViewModel(
    private val novelRepository: NovelRepository,
    private val followedNovels: FollowedNovelsStore,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = mutableUiState.asStateFlow()

    private var nextPage = 0
    private var searchJob: Job? = null

    /** The page request in flight, which a refresh cancels so that the answer to an older filter never lands. */
    private var pageJob: Job? = null

    init {
        refresh()
        loadGenres()
        loadShowcase()
        viewModelScope.launch {
            followedNovels.ids.collect { ids -> mutableUiState.update { it.copy(followedNovelIds = ids) } }
        }
    }

    fun onAction(action: ExploreAction) {
        when (action) {
            is ExploreAction.ChangeQuery -> changeQuery(action.query)
            is ExploreAction.SelectGenre -> changeFilter { it.withGenreToggled(action.genreId) }
            is ExploreAction.SelectSort -> selectSort(action.sort)
            is ExploreAction.SelectStatus -> selectStatus(action.status)
            ExploreAction.ClearFilters -> changeFilter { ExploreFilter() }
            ExploreAction.LoadMore -> loadNextPage()
            ExploreAction.Retry -> refresh()
            is ExploreAction.ToggleLibrary -> viewModelScope.launch { followedNovels.toggle(action.novelId) }
            ExploreAction.TabShown -> viewModelScope.launch { followedNovels.refresh() }
            is ExploreAction.OpenNovel -> Unit
        }
    }

    private fun changeQuery(query: String) {
        mutableUiState.update { it.copy(filter = it.filter.copy(query = query)) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLIS)
            refresh()
        }
    }

    private fun selectSort(sort: ExploreSort) {
        if (uiState.value.filter.sort != sort) changeFilter { it.copy(sort = sort) }
    }

    private fun selectStatus(status: ExploreStatus) {
        if (uiState.value.filter.status != status) changeFilter { it.copy(status = status) }
    }

    private fun changeFilter(change: (ExploreFilter) -> ExploreFilter) {
        mutableUiState.update { it.copy(filter = change(it.filter)) }
        refresh()
    }

    /** Reads the current filter, the query included, so a search still waiting for its debounce is dropped. */
    private fun refresh() {
        searchJob?.cancel()
        pageJob?.cancel()
        nextPage = 0
        mutableUiState.update { it.loadingFirstPage() }
        pageJob = viewModelScope.launch { loadPage(firstPage = true) }
    }

    private fun loadNextPage() {
        if (!uiState.value.canLoadNextPage) return
        mutableUiState.update { it.loadingNextPage() }
        pageJob = viewModelScope.launch { loadPage(firstPage = false) }
    }

    private suspend fun loadPage(firstPage: Boolean) {
        when (val result = novelRepository.getNovels(nextPage, uiState.value.filter.toRequest())) {
            is ApiResult.Success -> {
                mutableUiState.update { it.withPage(result.data, firstPage) }
                nextPage += 1
            }
            is ApiResult.Error -> mutableUiState.update { it.withFailure(result.userMessage(), firstPage) }
        }
    }

    private fun loadGenres() {
        viewModelScope.launch {
            val genres = novelRepository.getGenres()

            if (genres is ApiResult.Success) mutableUiState.update { it.copy(genres = genres.data) }
        }
    }

    /** A failed row stays empty and hides itself: the showcase never blocks the catalogue. */
    private fun loadShowcase() {
        viewModelScope.launch {
            val recent = novelRepository.firstNovels(ExploreSort.RECENT)
            val popular = novelRepository.firstNovels(ExploreSort.POPULARITY)
            mutableUiState.update { it.copy(showcase = ExploreShowcase.of(recent = recent, popular = popular)) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ExploreViewModel(container.novelRepository, FollowedNovelsStore(container.libraryRepository))
            }
        }
    }
}

private suspend fun NovelRepository.firstNovels(sort: ExploreSort): List<NovelResponse> =
    getNovels(page = 0, filter = NovelFilter(sort = sort.id)).dataOrNull()?.content.orEmpty()
