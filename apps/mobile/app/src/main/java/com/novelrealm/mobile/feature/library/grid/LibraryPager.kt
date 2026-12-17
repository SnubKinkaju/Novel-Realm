// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/library/components/LibraryPager.kt
// and GlobalSearchItem.kt.
// Modified for Novel Realm: manga renamed novel; one grid for the four display modes, each novel keyed by its id so
// that a change of the library moves its cover rather than drawing the page again; the display read from the state.
package com.novelrealm.mobile.feature.library.grid

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.grid.LazyLibraryGrid
import com.novelrealm.mobile.core.designsystem.grid.LibraryGridLayout
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.feature.library.pipeline.LibraryItem

private val GRID_PADDING = NrSpace.sm

/** One page of the pager: its category and the novels it shows. */
private data class LibraryPage(val category: Category, val items: List<LibraryItem>)

@Composable
internal fun LibraryPager(state: PagerState, pages: LibraryPages, contentPadding: PaddingValues,
    onEvent: (LibraryPageEvent) -> Unit) {
    HorizontalPager(
        state = state,
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.Top,
        key = { page -> pages.categories.getOrNull(page)?.id ?: page },
    ) { page ->
        // Only the page shown and those beside it compose
        if (page !in (state.currentPage - 1)..(state.currentPage + 1)) return@HorizontalPager

        val category = pages.categories.getOrNull(page) ?: return@HorizontalPager
        val items = pages.itemsOf(category)

        if (items.isEmpty()) {
            EmptyPage(pages, contentPadding, onEvent)
        } else {
            LibraryGrid(LibraryPage(category, items), pages, contentPadding, onEvent)
        }
    }
}

@Composable
private fun LibraryGrid(page: LibraryPage, pages: LibraryPages, contentPadding: PaddingValues,
    onEvent: (LibraryPageEvent) -> Unit) {
    val display = pages.display
    val list = display.displayMode == LibraryDisplayMode.List
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (list) 0 else if (landscape) display.landscapeColumns else display.portraitColumns
    val bottom = contentPadding.calculateBottomPadding()
    val layout = LibraryGridLayout(list, columns).let { grid ->
        grid.copy(padding = if (list) PaddingValues(bottom = bottom) else {
            PaddingValues(start = GRID_PADDING, top = GRID_PADDING, end = GRID_PADDING, bottom = GRID_PADDING + bottom)
        })
    }

    LazyLibraryGrid(layout, rememberLazyGridState(), Modifier.fillMaxSize()) {
        globalSearchItem(pages.searchQuery, onEvent)

        items(page.items, key = { it.id }, contentType = { display.displayMode }) { item ->
            val look = LibraryCoverLook(display.displayMode, item.id in pages.selection, display.showContinueButton)
            val actions = remember(page.category, item.id, onEvent) {
                LibraryCoverActions({ onEvent(LibraryPageEvent.Press(page.category, item.id)) },
                    { onEvent(LibraryPageEvent.Hold(page.category, item.id)) },
                    { onEvent(LibraryPageEvent.Resume(item.id)) })
            }

            LibraryCover(item, look, actions)
        }
    }
}

private fun LazyGridScope.globalSearchItem(searchQuery: String?, onEvent: (LibraryPageEvent) -> Unit) {
    if (searchQuery.isNullOrEmpty()) return

    item(key = GLOBAL_SEARCH_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = GLOBAL_SEARCH_KEY) {
        GlobalSearchItem(searchQuery, { onEvent(LibraryPageEvent.GlobalSearch) })
    }
}

private const val GLOBAL_SEARCH_KEY = "library_global_search"

@Composable
private fun GlobalSearchItem(searchQuery: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    NrButton(NrButtonSpec(stringResource(R.string.library_global_search_label, searchQuery), NrButtonKind.Text),
        onClick, modifier.fillMaxWidth())
}

/** Mihon's empty page: no result for the search, no match for the filters, or a category with no novel yet. */
@Composable
private fun EmptyPage(pages: LibraryPages, contentPadding: PaddingValues, onEvent: (LibraryPageEvent) -> Unit) {
    val message = when {
        !pages.searchQuery.isNullOrEmpty() -> R.string.common_no_results_empty
        pages.hasActiveFilters -> R.string.library_no_matches_empty
        else -> R.string.library_shelf_empty
    }

    Column(Modifier.fillMaxSize().padding(contentPadding).padding(GRID_PADDING)) {
        pages.searchQuery?.takeIf { it.isNotEmpty() }?.let { query ->
            GlobalSearchItem(query, { onEvent(LibraryPageEvent.GlobalSearch) },
                Modifier.align(Alignment.CenterHorizontally))
        }

        EmptyScreen(stringResource(message), Modifier.weight(1f))
    }
}
