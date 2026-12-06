package com.novelrealm.mobile.feature.explore.catalog

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.novelrealm.mobile.feature.explore.results.CatalogResults
import com.novelrealm.mobile.feature.explore.results.ReaderResults
import com.novelrealm.mobile.feature.explore.results.RecentSearches
import com.novelrealm.mobile.feature.explore.search.SearchControls

@Composable
internal fun ExploreGrid(state: ExploreUiState, display: BrowseDisplay,
    send: (ExploreAction) -> Unit, modifier: Modifier = Modifier) {
    val keyboard = LocalSoftwareKeyboardController.current
    val browse = key(state.filter.listing, state.filter.filters) { rememberLazyGridState() }
    val query = key(state.filter.query) { rememberLazyGridState() }
    val list = key(state.tab, state.filter.query) { rememberLazyListState() }
    val grid = if (state.filter.query.isBlank()) browse else query
    val showList = state.showsSuggestions || state.tab == SearchTab.Readers
    LaunchedEffect(display.scrollToTop, showList, list, grid) {
        display.scrollToTop.collect { if (showList) list.scrollToItem(0) else grid.scrollToItem(0) }
    }

    Column(modifier.fillMaxSize()) {
        SearchControls(state, send)

        when {
            state.showsSuggestions -> RecentSearches(state.recentQueries, list) {
                send(ExploreAction.ChangeQuery(it))
                send(ExploreAction.CommitQuery)
                keyboard?.hide()
            }

            state.tab == SearchTab.Readers -> key(state.filter.query) {
                ReaderResults(state, list, send)
            }
            else -> CatalogResults(state, display, grid, send)
        }
    }
}
