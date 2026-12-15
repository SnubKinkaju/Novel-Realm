// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/feature/migration/config/
// MigrationConfigScreenSheet.kt.
// Modified for Novel Realm: no switch to delete the downloads, which stay with the old novel; the preferences change
// through the actions of the screen.
package com.novelrealm.mobile.feature.explore.migrationconfig

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.data.migration.settings.MigrationSearchSettings
import com.novelrealm.mobile.core.designsystem.sheet.AdaptiveSheet
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.theme.header
import com.novelrealm.mobile.feature.explore.migrationdialogs.label

/** Mihon's sheet before a migration of several novels: the data carried, the added words and the search options. */
@Composable
internal fun MigrationOptionsSheet(state: MigrationConfigUiState, onAction: (MigrationConfigAction) -> Unit,
    events: MigrationSheetEvents, modifier: Modifier = Modifier) {
    var extraQuery by rememberSaveable { mutableStateOf("") }

    AdaptiveSheet(events.onDismiss, modifier) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(top = MaterialTheme.padding.medium)) {
                DataToMigrate(state.flags, onAction)
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.padding.extraSmall))

                OutlinedTextField(extraQuery, { extraQuery = it }, Modifier.fillMaxWidth().padding(
                    horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.extraSmall),
                    label = { Text(stringResource(R.string.migration_extra_query_label)) },
                    supportingText = { Text(stringResource(R.string.migration_extra_query_help)) }, singleLine = true)

                SearchOptions(state.search) { onAction(MigrationConfigAction.ChangeSearch(it)) }
            }

            HorizontalDivider()

            Button({ events.onStart(extraQuery.trim()) }, Modifier.fillMaxWidth().padding(
                horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small)) {
                Text(stringResource(R.string.migration_continue_label))
            }
        }
    }
}

@Composable
private fun DataToMigrate(flags: Set<MigrationFlag>, onAction: (MigrationConfigAction) -> Unit) = Column {
    Text(stringResource(R.string.migration_data_to_migrate_header), Modifier.fillMaxWidth()
        .padding(top = MaterialTheme.padding.extraSmall).padding(horizontal = MaterialTheme.padding.medium),
        style = MaterialTheme.typography.header)

    Spacer(Modifier.height(MaterialTheme.padding.extraSmall))

    FlowRow(Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.padding.medium)
        .padding(bottom = MaterialTheme.padding.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
        MigrationFlag.entries.forEach { flag ->
            val selected = flag in flags

            FilterChip(selected, { onAction(MigrationConfigAction.ToggleFlag(flag)) },
                label = { Text(stringResource(flag.label)) },
                leadingIcon = { if (selected) Icon(Icons.Rounded.Check, null) })
        }
    }
}

@Composable
private fun SearchOptions(search: MigrationSearchSettings, change: (MigrationSearchSettings) -> Unit) = Column {
    SwitchItem(SwitchText(stringResource(R.string.migration_hide_unmatched_title)), search.hideUnmatched) {
        change(search.copy(hideUnmatched = !search.hideUnmatched))
    }

    SwitchItem(SwitchText(stringResource(R.string.migration_hide_without_updates_title),
        stringResource(R.string.migration_hide_without_updates_subtitle)), search.hideWithoutUpdates) {
        change(search.copy(hideWithoutUpdates = !search.hideWithoutUpdates))
    }

    HorizontalDivider(Modifier.padding(vertical = MaterialTheme.padding.extraSmall))

    ListItem(leadingContent = { Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = {
            Text(stringResource(R.string.migration_enhanced_options_warning), color = MaterialTheme.colorScheme.error)
        })

    SwitchItem(SwitchText(stringResource(R.string.migration_deep_search_title),
        stringResource(R.string.migration_deep_search_subtitle)), search.deepSearch) {
        change(search.copy(deepSearch = !search.deepSearch))
    }

    SwitchItem(SwitchText(stringResource(R.string.migration_prioritize_by_chapters_title),
        stringResource(R.string.migration_prioritize_by_chapters_subtitle)), search.prioritizeByChapters) {
        change(search.copy(prioritizeByChapters = !search.prioritizeByChapters))
    }
}

private data class SwitchText(val title: String, val subtitle: String? = null)

@Composable
private fun SwitchItem(text: SwitchText, checked: Boolean, onClick: () -> Unit) {
    ListItem(headlineContent = { Text(text.title) }, Modifier.clickable(onClick = onClick),
        supportingContent = text.subtitle?.let { { Text(it) } },
        trailingContent = { Switch(checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent))
}
