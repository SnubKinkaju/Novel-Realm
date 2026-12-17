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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.data.migration.settings.MigrationSearchSettings
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.chip.NrFilterChip
import com.novelrealm.mobile.core.designsystem.chip.NrTogglePill
import com.novelrealm.mobile.core.designsystem.choice.NrChoiceRow
import com.novelrealm.mobile.core.designsystem.choice.NrSwitchRow
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.field.NrTextField
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.sheet.AdaptiveSheet
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.feature.explore.migrationdialogs.label

/** Mihon's sheet before a migration of several novels: the data carried, the added words and the search options. */
@Composable
internal fun MigrationOptionsSheet(state: MigrationConfigUiState, onAction: (MigrationConfigAction) -> Unit,
    events: MigrationSheetEvents, modifier: Modifier = Modifier) {
    var extraQuery by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }

    AdaptiveSheet(events.onDismiss, modifier) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(top = NrSpace.lg)) {
                DataToMigrate(state.flags, onAction)
                NrDivider(Modifier.padding(vertical = NrSpace.xs))

                NrTextField(
                    NrFieldModel(extraQuery, stringResource(R.string.migration_extra_query_label),
                        help = stringResource(R.string.migration_extra_query_help)),
                    NrFieldEvents({ extraQuery = it }), Modifier.fillMaxWidth()
                        .padding(horizontal = NrSpace.lg, vertical = NrSpace.xs))

                SearchOptions(state.search) { onAction(MigrationConfigAction.ChangeSearch(it)) }
            }

            NrDivider()

            NrButton(NrButtonSpec(stringResource(R.string.migration_continue_label)),
                { events.onStart(extraQuery.text.trim()) },
                Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.sm))
        }
    }
}

@Composable
private fun DataToMigrate(flags: Set<MigrationFlag>, onAction: (MigrationConfigAction) -> Unit) = Column {
    NrText(NrTextRole.Header, stringResource(R.string.migration_data_to_migrate_header), Modifier.fillMaxWidth()
        .padding(top = NrSpace.xs).padding(horizontal = NrSpace.lg))

    Spacer(Modifier.height(NrSpace.xs))

    FlowRow(Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg)
        .padding(bottom = NrSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        MigrationFlag.entries.forEach { flag ->
            val selected = flag in flags

            NrFilterChip(NrTogglePill(stringResource(flag.label), selected),
                { onAction(MigrationConfigAction.ToggleFlag(flag)) },
                icon = if (selected) Icons.Rounded.Check else null)
        }
    }
}

@Composable
private fun SearchOptions(search: MigrationSearchSettings, change: (MigrationSearchSettings) -> Unit) = Column {
    NrSwitchRow(NrChoiceRow(stringResource(R.string.migration_hide_unmatched_title)), search.hideUnmatched,
        { change(search.copy(hideUnmatched = it)) })

    NrSwitchRow(NrChoiceRow(stringResource(R.string.migration_hide_without_updates_title),
        stringResource(R.string.migration_hide_without_updates_subtitle)), search.hideWithoutUpdates,
        { change(search.copy(hideWithoutUpdates = it)) })

    NrDivider(Modifier.padding(vertical = NrSpace.xs))

    NrListRow(NrRowSpec(stringResource(R.string.migration_enhanced_options_warning), destructive = true),
        leading = { NrIcon(NrIconSpec(Icons.Rounded.Warning), tint = MaterialTheme.colorScheme.error) })

    NrSwitchRow(NrChoiceRow(stringResource(R.string.migration_deep_search_title),
        stringResource(R.string.migration_deep_search_subtitle)), search.deepSearch,
        { change(search.copy(deepSearch = it)) })

    NrSwitchRow(NrChoiceRow(stringResource(R.string.migration_prioritize_by_chapters_title),
        stringResource(R.string.migration_prioritize_by_chapters_subtitle)), search.prioritizeByChapters,
        { change(search.copy(prioritizeByChapters = it)) })
}
