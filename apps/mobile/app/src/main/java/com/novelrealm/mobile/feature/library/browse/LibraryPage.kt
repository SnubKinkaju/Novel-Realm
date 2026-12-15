// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.browse

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.data.library.display.MAX_LIBRARY_COLUMNS
import com.novelrealm.mobile.core.designsystem.grid.LazyLibraryGrid
import com.novelrealm.mobile.core.designsystem.grid.LibraryGridLayout
import com.novelrealm.mobile.core.designsystem.paging.NrLoadingFooter
import com.novelrealm.mobile.core.designsystem.paging.NrPageError
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.ui.paging.LoadMoreEffect
import com.novelrealm.mobile.feature.library.cache.keptItems
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.tabs.LibraryTab

@Composable
internal fun LibraryPage(pages: LibraryPages, tab: LibraryTab, onEvent: (PageEvent) -> Unit) {
    val state = pages.state
    val current = tab.matches(state.criteria)
    val grid = rememberLazyGridState()

    if (current) LaunchedEffect(grid, pages.scrollToTop) { pages.scrollToTop.collect { grid.scrollToItem(0) } }

    if (current) VisibleCovers(grid, state, onEvent)

    if (current && state.canLoadMore && state.pageError == null) {
        LoadMoreEffect(grid, state.visibleItems.size) { onEvent(PageEvent.LoadMore) }
    }

    val items = if (current) state.visibleItems.takeIf { it.isNotEmpty() || state.result != null } else {
        state.keptItems(tab.key)
    }

    when {
        items == null -> LoadingScreen()
        items.isEmpty() -> EmptyShelf(emptyShelf(state, tab, onEvent))
        else -> ShelfGrid(ShelfContent(state, items, footer = current), grid, onEvent)
    }
}

private data class ShelfContent(val state: LibraryUiState, val items: List<LibraryItemResponse>, val footer: Boolean)

@Composable
private fun ShelfGrid(content: ShelfContent, grid: LazyGridState, onEvent: (PageEvent) -> Unit) {
    val state = content.state
    val display = state.display
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val count = if (landscape) display.landscapeColumns else display.portraitColumns
    val list = display.layout == LibraryLayout.LIST
    val covers = remember(content.items, display, state.downloads, state.selection, state.resumeTargets,
        state.filingShelfId, state.coverHeaders) { content.items.map(state::coverOf) }

    val layout = LibraryGridLayout(list, count.coerceAtMost(MAX_LIBRARY_COLUMNS), listVerticalInset = 8.dp)
    LazyLibraryGrid(layout, grid, Modifier.fillMaxSize()) {
        shelfItems(covers, display.layout, onEvent)

        if (content.footer) moreFooter(state, onEvent)
    }
}

private fun LazyGridScope.shelfItems(covers: List<LibraryCoverUiState>, layout: LibraryLayout,
    onEvent: (PageEvent) -> Unit) {
    items(covers, key = { it.id }, contentType = { layout }) { cover ->
        LibraryCover(cover, layout, onEvent)
    }
}

private fun LazyGridScope.moreFooter(state: LibraryUiState, onEvent: (PageEvent) -> Unit) {
    val error = state.pageError

    when {
        state.loadingMore -> item(key = "more", span = { GridItemSpan(maxLineSpan) }) { NrLoadingFooter() }
        error != null -> item(key = "more", span = { GridItemSpan(maxLineSpan) }) {
            NrPageError(error.resolve(), { onEvent(PageEvent.LoadMore) })
        }
    }
}

internal sealed interface PageEvent {
    data class Press(val id: Long) : PageEvent
    data class Hold(val id: Long) : PageEvent
    data class Resume(val novelId: Long, val chapterId: Long) : PageEvent
    data class Visible(val ids: Set<Long>) : PageEvent
    data object LoadMore : PageEvent
    data object Explore : PageEvent
}


@Composable
private fun VisibleCovers(grid: LazyGridState, state: LibraryUiState, onEvent: (PageEvent) -> Unit) {
    val latest by rememberUpdatedState(onEvent)
    val eligible = remember(state.visibleItems) {
        state.visibleItems.filter { it.totalChapters > it.readChapters }.mapTo(mutableSetOf()) { it.novel.id }
    }

    val enabled = state.display.coverPlay && !state.selecting

    LaunchedEffect(grid, eligible, enabled) {
        if (enabled) {
            snapshotFlow { grid.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? Long }.toSet() intersect eligible }
                .collect { latest(PageEvent.Visible(it)) }
        } else latest(PageEvent.Visible(emptySet()))
    }
}
