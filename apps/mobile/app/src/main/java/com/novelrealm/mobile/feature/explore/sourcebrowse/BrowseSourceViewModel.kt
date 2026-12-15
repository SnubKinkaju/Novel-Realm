// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/
// BrowseSourceViewModel.kt.
// Modified for Novel Realm: one onAction entry; the novels of the site are paged as they are, with no local copy and
// no library to hide them by, the library seen apart in its panel; closing the search goes back to the popular novels
// rather than leaving the screen; the default filters, which a source may read from a file, are built off the main
// thread.
package com.novelrealm.mobile.feature.explore.sourcebrowse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.paging.cachedIn
import com.novelrealm.mobile.core.data.catalog.CatalogDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.browse.SourceListing
import com.novelrealm.mobile.core.data.source.browse.coverHeaders
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.explore.novelgrid.BrowseLayout
import com.novelrealm.mobile.feature.explore.novelgrid.GridColumns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The browse of one source: its popular or latest novels, or a search with its filters, page by page. */
class BrowseSourceViewModel(
    private val sourceBrowseRepository: SourceBrowseRepository,
    private val catalogDisplayStore: CatalogDisplayStore,
    private val libraryDisplayStore: LibraryDisplayStore,
    saved: SavedStateHandle,
) : ViewModel() {
    private val route = saved.toRoute<BrowseSourceRoute>()
    private val state = MutableStateFlow(BrowseSourceUiState(
        sourceId = route.sourceId,
        listing = if (route.latest) SourceListing.Latest else SourceListing.Popular,
        layout = BrowseLayout.entries.firstOrNull { it.name == catalogDisplayStore.read() } ?: BrowseLayout.Compact,
        columns = libraryDisplayStore.columns(),
    ))

    val uiState: StateFlow<BrowseSourceUiState> = state.asStateFlow()
    private var source: CatalogueSource? = null

    init {
        viewModelScope.launch { open() }
    }

    fun onAction(action: BrowseSourceAction) {
        when (action) {
            is BrowseSourceAction.SelectListing -> {
                resetFilters()
                show(if (action.latest) SourceListing.Latest else SourceListing.Popular, toolbarQuery = null)
            }
            is BrowseSourceAction.ChangeQuery -> changeQuery(action.query)
            is BrowseSourceAction.Search -> search(query = action.query)
            is BrowseSourceAction.ShowFilters -> state.update { it.copy(filtersShown = action.shown) }
            is BrowseSourceAction.UpdateFilters -> state.update { it.copy(filters = FilterList(action.filters.list)) }
            BrowseSourceAction.ResetFilters -> resetFilters()
            BrowseSourceAction.ApplyFilters -> search(filters = state.value.filters)
            is BrowseSourceAction.SetLayout -> {
                catalogDisplayStore.write(action.layout.name)
                state.update { it.copy(layout = action.layout) }
            }
            BrowseSourceAction.ReadColumns -> state.update { it.copy(columns = libraryDisplayStore.columns()) }
        }
    }

    private suspend fun open() {
        val found = sourceBrowseRepository.source(route.sourceId)

        if (found == null) {
            state.update { it.copy(missing = true) }

            return
        }

        val filters = sourceBrowseRepository.filters(found)

        source = found
        sourceBrowseRepository.markUsed(found.id)
        state.update {
            it.copy(source = BrowsedSource(found.name, found.supportsLatest, sourceBrowseRepository.homeUrl(found),
                found.coverHeaders()), filters = filters)
        }

        val query = route.query

        when {
            query == null -> show(state.value.listing, toolbarQuery = null)
            route.genre -> searchGenre(query)
            else -> search(query = query)
        }
    }

    private fun show(listing: SourceListing, toolbarQuery: String?) {
        val browsed = source ?: return

        state.update {
            it.copy(listing = listing, toolbarQuery = toolbarQuery,
                novels = sourceBrowseRepository.novels(browsed, listing).cachedIn(viewModelScope))
        }
    }

    private fun changeQuery(query: String?) {
        val listing = state.value.listing

        state.update { it.copy(toolbarQuery = query) }

        if (query == null && listing is SourceListing.Search && listing.query.isNotBlank()) {
            show(SourceListing.Popular, toolbarQuery = null)
        }
    }

    private fun resetFilters() {
        val browsed = source ?: return

        viewModelScope.launch {
            val defaults = sourceBrowseRepository.filters(browsed)

            state.update { it.copy(filters = defaults) }
        }
    }

    /** Mihon's search: the query and the filters of the current search, each replaced when given. */
    private fun search(query: String? = null, filters: FilterList? = null) {
        val browsed = source ?: return

        viewModelScope.launch {
            val searching = state.value.listing is SourceListing.Search
            val fresh = if (searching) null else sourceBrowseRepository.filters(browsed)
            // A search that began while the default filters were read is the one this search goes on from.
            val current = state.value.listing as? SourceListing.Search ?: SourceListing.Search("", checkNotNull(fresh))
            val next = current.copy(query = query ?: current.query, filters = filters ?: current.filters)

            show(next, toolbarQuery = next.query)
        }
    }

    /** Mihon's genre search: the filter of [genre] when the source has one, otherwise a search of its name. */
    private suspend fun searchGenre(genre: String) {
        val defaults = sourceBrowseRepository.filters(source ?: return)
        val listing = SourceListing.Search(query = if (selectGenre(defaults, genre)) "" else genre, filters = defaults)

        state.update { it.copy(filters = defaults) }
        show(listing, toolbarQuery = listing.query.ifEmpty { null })
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                BrowseSourceViewModel(container.sourceBrowseRepository, container.catalogDisplayStore,
                    container.libraryDisplayStore, createSavedStateHandle())
            }
        }
    }
}

private fun LibraryDisplayStore.columns() = read().let { GridColumns(it.portraitColumns, it.landscapeColumns) }
