// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/browse/GlobalSearchScreen.kt and
// components/GlobalSearchToolbar.kt.
// Modified for Novel Realm: the bar and the chips of the Nr* kit, the chips on the colour of the bar; with no source to
// search, the screen says so; at its top, the list stays there while the rows reorder. The search of a migration,
// Mihon's MigrateSearchScreen, shows the same content without the filter of the sources.
package com.novelrealm.mobile.feature.explore.globalsearch

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbar
import com.novelrealm.mobile.core.designsystem.appbar.SearchToolbarOptions
import com.novelrealm.mobile.core.designsystem.appbar.pageChromeColor
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.feature.explore.shelving.BrowseLibraryPanel
import com.novelrealm.mobile.feature.explore.shelving.BrowseMembership

@Composable
fun GlobalSearchScreen(navigation: GlobalSearchNavigation, modifier: Modifier = Modifier,
    viewModel: GlobalSearchViewModel = viewModel(factory = GlobalSearchViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BrowseLibraryPanel { membership ->
        GlobalSearchContent(state, GlobalSearchLinks(navigation, membership), viewModel::onAction, modifier)
    }
}

/** Where the search leads, and the place of the novels it found in the library. */
internal data class GlobalSearchLinks(val navigation: GlobalSearchNavigation, val membership: BrowseMembership)

@Composable
internal fun GlobalSearchContent(state: GlobalSearchUiState, links: GlobalSearchLinks,
    onAction: (GlobalSearchAction) -> Unit, modifier: Modifier = Modifier) {
    val navigation = links.navigation
    val query by rememberUpdatedState(state.searchQuery)
    val results = remember(navigation, links.membership, state.picking) {
        val openSource: ((Long) -> Unit)? = if (state.picking) null
            else { sourceId -> navigation.onOpenSource(sourceId, query.trim()) }

        ResultLinks(openSource, navigation.onOpenNovel, links.membership)
    }

    Scaffold(modifier, bars = ScaffoldBars(topBar = { scroll ->
        GlobalSearchToolbar(state, navigation.onBack, onAction, scroll)
    }, snackbarHost = { NrSnackbarHost(links.membership.notices) })) { padding ->
        if (state.noSources) {
            val message = if (state.picking) R.string.explore_global_search_no_targets_empty
                else R.string.explore_global_search_no_sources_empty

            EmptyScreen(stringResource(message), Modifier.padding(padding))
        } else {
            LazyColumn(state = rememberResultListState(state.shownItems), contentPadding = padding) {
                items(state.shownItems, key = { it.source.id }) { search ->
                    GlobalSearchResultItem(search, results, Modifier.animateItem())
                }
            }
        }
    }
}

/**
 * The rows reorder as the sources answer, those with results first. A list follows its first row by default: at the
 * top, a first row still searching that sinks below the others would carry the list along to the middle. There the top
 * stays shown; further down, the first row shown stays in place.
 */
@Composable
private fun rememberResultListState(rows: List<SourceSearch>): LazyListState {
    val list = rememberLazyListState()
    val order = rows.map { it.source.id }
    val shown = remember { ShownOrder(order) }

    SideEffect {
        if (shown.ids != order) {
            shown.ids = order

            if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0) list.requestScrollToItem(0)
        }
    }

    return list
}

/** The order of the rows the list last laid out. */
private class ShownOrder(var ids: List<Long>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlobalSearchToolbar(state: GlobalSearchUiState, onBack: () -> Unit, onAction: (GlobalSearchAction) -> Unit,
    scroll: TopAppBarScrollBehavior) {
    Column(Modifier.fillMaxWidth().background(pageChromeColor())) {
        Box {
            SearchToolbar(state.searchQuery, { onAction(GlobalSearchAction.ChangeQuery(it.orEmpty())) },
                options = SearchToolbarOptions(navigateUp = onBack, onClickCloseSearch = onBack,
                    placeholderText = stringResource(R.string.explore_global_search_hint),
                    onSearch = { onAction(GlobalSearchAction.Search) }, scrollBehavior = scroll))

            if (state.progress in 1..<state.total) {
                LinearProgressIndicator(progress = { state.progress / state.total.toFloat() },
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth())
            }
        }

        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = MaterialTheme.padding.small),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            verticalAlignment = Alignment.CenterVertically) {
            if (!state.picking) {
                SearchChip(stringResource(R.string.explore_pinned_header), Icons.Outlined.PushPin, state.pinnedOnly) {
                    onAction(GlobalSearchAction.SetPinnedOnly(true))
                }

                SearchChip(stringResource(R.string.explore_global_search_all_label), Icons.Outlined.DoneAll,
                    !state.pinnedOnly) { onAction(GlobalSearchAction.SetPinnedOnly(false)) }

                VerticalDivider(Modifier.height(FilterChipDefaults.Height))
            }

            SearchChip(stringResource(R.string.explore_global_search_has_results_label), Icons.Outlined.FilterList,
                state.onlyShowHasResults) { onAction(GlobalSearchAction.ToggleHasResults) }
        }

        NrDivider()
    }
}

@Composable
private fun SearchChip(label: String, icon: ImageVector, selected: Boolean, select: () -> Unit) {
    FilterChip(selected = selected, onClick = select, label = { NrText(NrTextRole.Label, label) },
        leadingIcon = { NrIcon(NrIconSpec(icon, size = FilterChipDefaults.IconSize)) })
}
