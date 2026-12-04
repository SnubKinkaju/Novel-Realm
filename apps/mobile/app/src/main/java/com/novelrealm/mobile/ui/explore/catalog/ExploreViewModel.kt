package com.novelrealm.mobile.ui.explore.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelFiltersDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.catalog.NovelRepository
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import com.novelrealm.mobile.ui.explore.editorial.ExploreShowcase
import com.novelrealm.mobile.ui.explore.filters.ExploreFilters
import com.novelrealm.mobile.ui.explore.filters.ExploreSort
import com.novelrealm.mobile.ui.explore.filters.ExploreStatus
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
    libraryRepository: LibraryRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = mutableState.asStateFlow()

    val followedNovels = FollowedNovelsStore(libraryRepository, viewModelScope)

    private var nextPage = 0
    private var searchJob: Job? = null

    /** The page request in flight, which a refresh cancels so that the answer to older filters never lands. */
    private var pageJob: Job? = null

    init {
        refresh()
        loadGenres()
        followedNovels.refresh()
        loadShowcase()
    }

    fun onQueryChange(query: String) {
        mutableState.update { it.copy(filters = it.filters.copy(query = query)) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLIS)
            refresh()
        }
    }

    fun onGenreSelected(genreId: Long?) {
        mutableState.update { it.copy(filters = it.filters.withGenreToggled(genreId)) }
        refresh()
    }

    fun onSortSelected(sort: ExploreSort) {
        if (state.value.filters.sort == sort) return
        mutableState.update { it.copy(filters = it.filters.copy(sort = sort)) }
        refresh()
    }

    fun onStatusSelected(status: ExploreStatus) {
        if (state.value.filters.status == status) return
        mutableState.update { it.copy(filters = it.filters.copy(status = status)) }
        refresh()
    }

    fun clearFilters() {
        mutableState.update { it.copy(filters = ExploreFilters()) }
        refresh()
    }

    /** Reads the current filters, the query included, so a search still waiting for its debounce is dropped. */
    fun refresh() {
        searchJob?.cancel()
        pageJob?.cancel()
        nextPage = 0
        mutableState.update {
            it.copy(isLoading = true, isLoadingMore = false, error = null, pageError = null, endReached = false)
        }
        pageJob = viewModelScope.launch { loadPage(firstPage = true) }
    }

    fun loadNextPage() {
        if (!state.value.canLoadNextPage) return
        mutableState.update { it.copy(isLoadingMore = true, pageError = null) }
        pageJob = viewModelScope.launch { loadPage(firstPage = false) }
    }

    private suspend fun loadPage(firstPage: Boolean) {
        when (val result = novelRepository.getNovels(nextPage, state.value.filters.toRequest())) {
            is ApiResult.Success -> {
                mutableState.update { it.withPage(result.data, firstPage) }
                nextPage += 1
            }
            is ApiResult.Error -> mutableState.update { it.withFailure(result.userMessage(), firstPage) }
        }
    }

    private fun loadGenres() {
        viewModelScope.launch {
            val genres = novelRepository.getGenres()
            if (genres is ApiResult.Success) mutableState.update { it.copy(genres = genres.data) }
        }
    }

    /** A failed row stays empty and hides itself: the showcase never blocks the catalogue. */
    private fun loadShowcase() {
        viewModelScope.launch {
            val recent = novelRepository.firstNovels(ExploreSort.RECENT)
            val popular = novelRepository.firstNovels(ExploreSort.POPULARITY)
            mutableState.update { it.copy(showcase = ExploreShowcase.of(recent = recent, popular = popular)) }
        }
    }
}

private suspend fun NovelRepository.firstNovels(sort: ExploreSort): List<NovelDto> =
    getNovels(page = 0, filters = NovelFiltersDto(sort = sort.id)).dataOrNull()?.content.orEmpty()
