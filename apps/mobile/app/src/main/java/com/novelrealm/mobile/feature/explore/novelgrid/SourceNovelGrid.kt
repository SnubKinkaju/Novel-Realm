// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/browse/BrowseSourceScreen.kt
// (BrowseSourceContent) and components/BrowseSourceComfortableGrid.kt, BrowseSourceCompactGrid.kt and
// BrowseSourceList.kt.
// Modified for Novel Realm: one lazy grid of the kit for the three modes, and the failure of a next page in the
// footer of the grid, where Mihon shows a snackbar; a next page with nothing ends the list; each card collects its row
// with the lifecycle of the screen.
package com.novelrealm.mobile.feature.explore.novelgrid

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.source.browse.NoResultsException
import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.designsystem.grid.LazyLibraryGrid
import com.novelrealm.mobile.core.designsystem.grid.LibraryGridLayout
import com.novelrealm.mobile.core.designsystem.paging.NrLoadingFooter
import com.novelrealm.mobile.core.designsystem.paging.NrPageError
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreenCommand
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.siteerror.siteErrorText
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun SourceNovelGrid(novels: LazyPagingItems<StateFlow<Novel>>, display: NovelGridDisplay,
    modifier: Modifier = Modifier) {
    val refresh = novels.loadState.refresh
    // Saved with the screen, and above the states shown before the first novels, as Mihon's grid: back from a novel or
    // recreated, the browse opens where the member left it. Another listing or search is new pages, at their top.
    val grid = rememberSaveable(novels, saver = LazyGridState.Saver) { LazyGridState() }

    when {
        novels.itemCount == 0 && refresh is LoadState.Loading -> LoadingScreen(modifier)
        novels.itemCount == 0 -> EmptyScreen(emptyMessage(refresh), modifier, emptyActions(novels, display))
        else -> LazyLibraryGrid(LibraryGridLayout(display.layout == BrowseLayout.List, display.columns), grid,
            modifier.fillMaxSize()) {
            items(novels.itemCount, key = novels.itemKey { it.value.id }, contentType = { "novel" }) { index ->
                novels[index]?.let { novel -> GridNovel(novel, display) }
            }

            appendFooter(novels)
        }
    }
}

@Composable
private fun emptyMessage(refresh: LoadState): String = when {
    refresh is LoadState.Error && refresh.error !is NoResultsException -> siteErrorText(refresh.error).resolve()
    else -> stringResource(R.string.common_no_results_empty)
}

@Composable
private fun emptyActions(novels: LazyPagingItems<StateFlow<Novel>>, display: NovelGridDisplay):
    List<EmptyScreenCommand> =
    listOfNotNull(
        EmptyScreenCommand(stringResource(R.string.common_retry), Icons.Outlined.Refresh, novels::refresh),
        display.openWebView?.let { EmptyScreenCommand(stringResource(R.string.explore_open_webview_label),
            Icons.Outlined.Public, it) },
    )

private fun LazyGridScope.appendFooter(novels: LazyPagingItems<StateFlow<Novel>>) {
    val append = novels.loadState.append
    val failed = append is LoadState.Error && append.error !is NoResultsException

    if (append !is LoadState.Loading && !failed) return

    item("footer", span = { GridItemSpan(maxLineSpan) }, contentType = "footer") {
        if (append is LoadState.Error) NrPageError(siteErrorText(append.error).resolve(), novels::retry)
        else NrLoadingFooter()
    }
}

/** A card, drawn from its row as it is now: Mihon's collected state of a manga of the browse. */
@Composable
private fun GridNovel(row: StateFlow<Novel>, display: NovelGridDisplay) {
    val novel by row.collectAsStateWithLifecycle()
    val holdLabel = stringResource(if (novel.favorite) R.string.ui_novel_remove_description
        else R.string.ui_novel_add_description)

    SourceCover(novel, SourceCoverLook(display.layout),
        GridSelection(false, { display.openNovel(novel.id) }, { display.holdNovel(novel) }, holdLabel))
}

/**
 * How the novels of a site show: the display mode and the covers per row, where a novel or the site opens, and what a
 * long press does to a novel.
 */
@Immutable
internal data class NovelGridDisplay(
    val layout: BrowseLayout,
    val columns: Int,
    val openNovel: (novelId: Long) -> Unit,
    val openWebView: (() -> Unit)?,
    val holdNovel: (novel: Novel) -> Unit = {},
)
