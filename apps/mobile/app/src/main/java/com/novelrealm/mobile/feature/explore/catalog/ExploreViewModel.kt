package com.novelrealm.mobile.feature.explore.catalog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.catalog.CatalogDisplayStore
import com.novelrealm.mobile.core.data.catalog.RecentQueryStore
import com.novelrealm.mobile.core.data.catalog.SearchRepository
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.explore.filters.ExploreFilter
import com.novelrealm.mobile.feature.explore.filters.ExploreFilters
import com.novelrealm.mobile.feature.explore.filters.ExploreListing
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal const val SEARCH_DEBOUNCE_MILLIS = 250L
private val savedFilters = Json {
    coerceInputValues = true
    ignoreUnknownKeys = true
}

/**
 * The catalogue. Its display is read from [catalogDisplayStore], its own layout, and [libraryDisplayStore], the covers
 * per row of the library.
 */
class ExploreViewModel(
    private val searchRepository: SearchRepository,
    private val recentQueryStore: RecentQueryStore,
    private val catalogDisplayStore: CatalogDisplayStore,
    private val libraryDisplayStore: LibraryDisplayStore,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val state = MutableStateFlow(saved.initialState(recentQueryStore.read(), catalogDisplayStore.read())
        .copy(columns = libraryDisplayStore.columns()))
    val uiState: StateFlow<ExploreUiState> = state.asStateFlow()
    private var browsePage: ExploreUiState? = null
    private var request: Job? = null
    private var genresRequest: Job? = null

    init {
        loadGenres()
        reload()
    }

    fun onAction(action: ExploreAction) {
        val current = state.value

        when (action) {
            is ExploreAction.ChangeQuery -> change(current.filter.copy(query = action.query), debounce = true)
            is ExploreAction.Filters -> filter(action)
            is ExploreAction.Display -> display(action)
            is ExploreAction.SelectTab -> if (action.tab != current.tab) {
                saved["tab"] = action.tab.name
                state.update { it.copy(tab = action.tab) }
                reload(debounce = current.filter.query.isNotBlank())
            }
            ExploreAction.LoadMore -> loadMore()
            ExploreAction.Retry -> reload(force = true)
            ExploreAction.RetryGenres -> loadGenres()
            ExploreAction.CommitQuery, is ExploreAction.OpenNovel, is ExploreAction.OpenReader ->
                rememberQuery()
            is ExploreAction.Search -> switchSearch(action.open)
            is ExploreAction.ToggleLibrary, ExploreAction.OpenFilters -> Unit
        }
    }

    private fun filter(action: ExploreAction.Filters) {
        val current = state.value

        when (action) {
            is ExploreAction.SelectListing -> {
                state.update { it.copy(draft = ExploreFilters()) }
                change(current.filter.copy(listing = action.listing, filters = ExploreFilters()))
            }
            is ExploreAction.EditFilters -> state.update { it.copy(draft = action.filters) }
            ExploreAction.ResetFilters -> state.update { it.copy(draft = ExploreFilters()) }
            ExploreAction.ApplyFilters -> change(current.filter.copy(listing = ExploreListing.FILTERED,
                filters = current.draft))
        }
    }

    private fun display(action: ExploreAction.Display) {
        when (action) {
            is ExploreAction.SetLayout -> {
                catalogDisplayStore.write(action.layout.name)
                state.update { it.copy(layout = action.layout) }
            }
            ExploreAction.ReadColumns -> state.update { it.copy(columns = libraryDisplayStore.columns()) }
        }
    }

    private fun switchSearch(open: Boolean) {
        if (open == state.value.searching) return
        saved["searching"] = open
        saved["tab"] = SearchTab.Novels.name

        val filter = state.value.filter.copy(query = "")
        saved["filter"] = Json.encodeToString(filter)
        state.update { it.copy(filter = filter, searching = open, tab = SearchTab.Novels) }
        reload()
    }

    private fun rememberQuery() {
        val entries = recentQueryStore.remember(state.value.filter.query)
        state.update { it.copy(recentQueries = entries) }
    }

    private fun change(filter: ExploreFilter, debounce: Boolean = false) {
        if (filter == state.value.filter) return
        saved["filter"] = Json.encodeToString(filter)
        state.update { it.copy(filter = filter) }
        reload(debounce)
    }

    private fun reload(debounce: Boolean = false, force: Boolean = false) {
        request?.cancel()

        val current = state.value
        val cached = browsePage?.takeIf { it.filter == current.filter && current.tab == SearchTab.Novels }

        if (cached != null && !force) {
            state.update { it.copy(novels = cached.novels, readers = emptyList(), isLoading = false,
                isLoadingMore = false, endReached = cached.endReached, nextPage = cached.nextPage,
                error = null, pageError = null) }
            return
        }

        val idle = current.tab == SearchTab.Readers && current.filter.query.isBlank()
        state.update { it.copy(novels = emptyList(), readers = emptyList(), isLoading = !idle,
            isLoadingMore = false, endReached = idle, nextPage = 0, error = null, pageError = null) }
        if (idle) return
        request = viewModelScope.launch {
            if (debounce) delay(SEARCH_DEBOUNCE_MILLIS)

            when {
                current.tab == SearchTab.Readers -> loadReaders(current.filter.query)
                else -> loadNovels(current.filter, first = true)
            }
        }
    }

    private fun loadMore() {
        val current = state.value

        if (!current.canLoadNextPage) return
        state.update { it.copy(isLoadingMore = true, pageError = null) }
        request = viewModelScope.launch { loadNovels(current.filter, first = false) }
    }

    private suspend fun loadNovels(filter: ExploreFilter, first: Boolean) {
        val result = searchRepository.novels(filter.toRequest(), state.value.nextPage)
        currentCoroutineContext().ensureActive()

        when (result) {
            is ApiResult.Success -> {
                state.update { it.withPage(result.data, first) }

                if (filter.query.isBlank()) browsePage = state.value
            }
            is ApiResult.Error -> state.update { it.withFailure(result, first) }
        }
    }

    private suspend fun loadReaders(query: String) {
        val result = searchRepository.readers(query.trim())
        currentCoroutineContext().ensureActive()

        when (result) {
            is ApiResult.Success -> state.update { it.copy(readers = result.data.items.distinctBy { user -> user.id },
                isLoading = false, endReached = true) }
            is ApiResult.Error -> state.update { it.withFailure(result, true) }
        }
    }

    private fun loadGenres() {
        if (genresRequest?.isActive == true) return
        state.update { it.copy(genresLoading = true, genreError = null) }
        genresRequest = viewModelScope.launch {
            when (val genres = searchRepository.getGenres()) {
                is ApiResult.Success -> state.update { it.copy(genres = genres.data, genresLoading = false) }
                is ApiResult.Error -> state.update { it.copy(genreError = genres, genresLoading = false) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ExploreViewModel(container.searchRepository, container.recentQueryStore(),
                    container.catalogDisplayStore, container.libraryDisplayStore, createSavedStateHandle())
            }
        }
    }
}

private fun LibraryDisplayStore.columns() = read().let { GridColumns(it.portraitColumns, it.landscapeColumns) }

private fun SavedStateHandle.initialState(recent: List<String>, layout: String?): ExploreUiState {
    val filter = get<String>("filter")?.let { savedFilters.decodeFromString<ExploreFilter>(it) } ?: ExploreFilter()
    val tab = get<String>("tab")?.let(SearchTab::valueOf) ?: SearchTab.Novels

    return ExploreUiState(filter = filter, tab = tab, searching = get<Boolean>("searching") == true,
        recentQueries = recent, layout = BrowseLayout.entries.firstOrNull { it.name == layout } ?: BrowseLayout.Compact)
}
