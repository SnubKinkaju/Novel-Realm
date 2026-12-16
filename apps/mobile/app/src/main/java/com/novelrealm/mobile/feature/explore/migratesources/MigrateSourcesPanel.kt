// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/browse/MigrateSourceScreen.kt and
// app/src/main/java/eu/kanade/tachiyomi/ui/browse/migration/sources/MigrateSourceTab.kt.
// Modified for Novel Realm: the rows of the Nr* kit with the initial of the source, no help guide in the bar, and a
// long press that does nothing, as a source here has no id worth copying.
package com.novelrealm.mobile.feature.explore.migratesources

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.migration.settings.MigrationSortDirection
import com.novelrealm.mobile.core.data.migration.settings.MigrationSortMode
import com.novelrealm.mobile.core.designsystem.badge.Badge
import com.novelrealm.mobile.core.designsystem.badge.BadgeGroup
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreenCommand
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.header
import com.novelrealm.mobile.core.ui.avatar.SourceIcon
import com.novelrealm.mobile.core.ui.avatar.SourceIconSize
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.feature.explore.languages.sourceLanguageName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun MigrateSourcesPanel(navigation: MigrateSourcesNavigation, modifier: Modifier = Modifier,
    viewModel: MigrateSourcesViewModel = viewModel(factory = MigrateSourcesViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction

    ReloadEffect(returnsOnly = true) { onAction(MigrateSourcesAction.Refresh) }

    when {
        state.isLoading -> LoadingScreen(modifier)
        state.error != null && state.isEmpty -> EmptyScreen(checkNotNull(state.error).resolve(), modifier, listOf(
            EmptyScreenCommand(stringResource(R.string.common_retry), Icons.Outlined.Refresh) {
                onAction(MigrateSourcesAction.Refresh)
            },
        ))
        state.isEmpty -> EmptyScreen(stringResource(R.string.explore_migrate_library_empty), modifier)
        else -> MigrateSourceList(state, navigation, onAction, modifier)
    }
}

@Composable
private fun MigrateSourceList(state: MigrateSourcesUiState, navigation: MigrateSourcesNavigation,
    onAction: (MigrateSourcesAction) -> Unit, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()

    LaunchedEffect(navigation.scrollToTop, list) { navigation.scrollToTop.collect { list.scrollToItem(0) } }

    LazyColumn(modifier, state = list) {
        stickyHeader(key = "header") { MigrateSourceHeader(state, onAction) }

        items(state.items, key = { "migrate-${it.siteKey}" }) { source ->
            MigrateSourceRow(source, { navigation.onOpenSource(source.siteKey) }, Modifier.animateItem())
        }
    }
}

@Composable
private fun MigrateSourceHeader(state: MigrateSourcesUiState, onAction: (MigrateSourcesAction) -> Unit) {
    Row(Modifier.background(MaterialTheme.colorScheme.background).padding(start = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.explore_migrate_selection_prompt), Modifier.weight(1f),
            style = MaterialTheme.typography.header)

        val alphabetical = state.sortMode == MigrationSortMode.Alphabetical
        val ascending = state.sortDirection == MigrationSortDirection.Ascending

        NrIconButton(NrIconButtonSpec(stringResource(if (alphabetical) R.string.explore_migrate_sort_alpha_label
            else R.string.explore_migrate_sort_count_label), if (alphabetical) Icons.Rounded.SortByAlpha
            else Icons.Rounded.Numbers), { onAction(MigrateSourcesAction.ToggleSortMode) })

        NrIconButton(NrIconButtonSpec(stringResource(if (ascending) R.string.explore_migrate_ascending_label
            else R.string.explore_migrate_descending_label), if (ascending) Icons.Rounded.ArrowUpward
            else Icons.Rounded.ArrowDownward), { onAction(MigrateSourcesAction.ToggleSortDirection) })
    }
}

@Composable
private fun MigrateSourceRow(source: LibrarySource, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val language = source.language.takeIf { it.isNotEmpty() }?.let { sourceLanguageName(it) }
    val supporting = listOfNotNull(language,
        stringResource(R.string.explore_migrate_not_installed_label).takeUnless { source.installed })

    NrListRow(NrRowSpec(source.name, supporting = supporting.joinToString(" · ").ifEmpty { null }, onClick = onClick,
        minHeight = SourceIconSize.row), modifier,
        leading = {
            SourceIcon(source.name, source.icon)
        },
    ) {
        BadgeGroup { Badge("${source.count}") }
    }
}

/** Where the Migrate tab leads: the novels of a source, and the shell's request to bring the list to its top. */
data class MigrateSourcesNavigation(
    val onOpenSource: (siteKey: String) -> Unit,
    val scrollToTop: Flow<Unit> = emptyFlow(),
)
