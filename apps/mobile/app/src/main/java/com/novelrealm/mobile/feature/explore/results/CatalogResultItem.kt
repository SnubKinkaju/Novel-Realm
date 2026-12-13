// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.results

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.grid.LazyLibraryGrid
import com.novelrealm.mobile.core.designsystem.grid.LibraryGridLayout
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.ui.paging.LoadMoreEffect
import com.novelrealm.mobile.feature.explore.catalog.BrowseDisplay
import com.novelrealm.mobile.feature.explore.catalog.BrowseLayout
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction
import com.novelrealm.mobile.feature.explore.catalog.ExploreUiState
import com.novelrealm.mobile.feature.explore.covers.BrowseCover

@Composable
internal fun CatalogResults(state: ExploreUiState, display: BrowseDisplay, grid: LazyGridState,
    send: (ExploreAction) -> Unit) {
    val layout = display.layout

    if (state.novels.isEmpty()) {
        if (state.isLoading) LoadingScreen()
        else ResultMessage(state.error,
            stringResource(com.novelrealm.mobile.R.string.common_no_results_empty)) {
            send(ExploreAction.Retry)
        }

        return
    }

    if (state.canLoadNextPage && state.pageError == null) {
        LoadMoreEffect(gridState = grid, onLoadMore = { send(ExploreAction.LoadMore) })
    }

    val list = layout == BrowseLayout.List
    LazyLibraryGrid(LibraryGridLayout(list, display.columns), grid, Modifier.fillMaxSize()) {
        items(state.novels, key = { it.id }) { book -> BrowseCover(book, layout, book.id in display.filed, send) }

        pageFooter(state, send)
    }
}

private fun LazyGridScope.pageFooter(state: ExploreUiState, send: (ExploreAction) -> Unit) {
    val footer = state.pageFooter ?: return

    item("footer", span = { GridItemSpan(maxLineSpan) }) {
        PageFooterItem(footer) { send(ExploreAction.LoadMore) }
    }
}
