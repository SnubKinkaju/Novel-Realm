// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/SourcesTab.kt and
// app/src/main/java/eu/kanade/presentation/browse/SourcesScreen.kt (SourcesScreen).
// Modified for Novel Realm: the empty list points to the Extensions tab, where a source is added.
package com.novelrealm.mobile.feature.explore.sources

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreenCommand
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import kotlinx.coroutines.flow.Flow

@Composable
fun SourcesPanel(navigation: SourcesNavigation, modifier: Modifier = Modifier,
    viewModel: SourcesViewModel = viewModel(factory = SourcesViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when {
        state.isLoading -> LoadingScreen(modifier)
        state.isEmpty && state.anyAdded -> {
            val filter = EmptyScreenCommand(stringResource(R.string.common_filter_label), Icons.Outlined.FilterList,
                navigation.onOpenFilter)

            EmptyScreen(stringResource(R.string.explore_sources_filtered_empty), modifier, listOf(filter))
        }
        state.isEmpty -> EmptyScreen(stringResource(R.string.explore_sources_empty), modifier)
        else -> SourceList(state.items, navigation, viewModel::onAction, modifier)
    }

    state.options?.let { SourceOptionsDialog(it, viewModel::onAction) }
}

@Composable
private fun SourceList(items: List<SourceListItem>, navigation: SourcesNavigation, onAction: (SourcesAction) -> Unit,
    modifier: Modifier = Modifier) {
    val list = rememberLazyListState()

    LaunchedEffect(navigation.scrollToTop, list) { navigation.scrollToTop.collect { list.scrollToItem(0) } }

    LazyColumn(modifier, state = list) {
        items(items, key = { it.key() }, contentType = { it::class }) { item ->
            when (item) {
                is SourceListItem.Header -> SourceHeader(item.language, Modifier.animateItem())
                is SourceListItem.Item -> SourceRow(item.source, SourceRowActions(
                    open = { latest -> navigation.onOpenSource(item.source.id, latest) },
                    options = { onAction(SourcesAction.ShowOptions(item.source)) },
                    togglePin = { onAction(SourcesAction.TogglePin(item.source.id)) },
                ), Modifier.animateItem())
            }
        }
    }
}

private fun SourceListItem.key(): String = when (this) {
    is SourceListItem.Header -> "header-$language"
    is SourceListItem.Item -> "source-${source.id}-${source.usedLast}"
}

/**
 * Where the Sources tab leads: a row to the browse of a source, its popular or its latest novels, and a list the
 * filter left empty to the filter of the sources.
 */
data class SourcesNavigation(
    val onOpenSource: (sourceId: Long, latest: Boolean) -> Unit,
    val scrollToTop: Flow<Unit>,
    val onOpenFilter: () -> Unit,
)
