// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/feature/migration/dialog/MigrateMangaDialog.kt.
// Modified for Novel Realm: the flags of the migration are the chapters and the categories, chosen through the
// screen that opens the dialog, and the reason a move failed shows in the dialog.
package com.novelrealm.mobile.feature.explore.migrationdialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.spacing.padding

private const val VEIL_ALPHA = 0.7f

/** Mihon's dialog of one migration: the data to include, then « Show », « Copy » or « Migrate ». */
@Composable
internal fun MigrateNovelDialog(prompt: MigrateNovelPrompt, events: MigrateNovelEvents, modifier: Modifier = Modifier) {
    if (prompt.migrating) {
        LoadingScreen(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = VEIL_ALPHA)))

        return
    }

    AlertDialog(onDismissRequest = events.onDismiss, modifier = modifier,
        title = { Text(stringResource(R.string.migration_what_to_include_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MigrationFlag.entries.forEach { flag -> FlagCheckbox(flag, flag in prompt.flags, events.onToggle) }

                prompt.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall)) {
                TextButton({
                    events.onDismiss()
                    events.onShow()
                }) { Text(stringResource(R.string.common_open_novel)) }

                Spacer(Modifier.weight(1f))

                TextButton({ events.onMigrate(true) }) { Text(stringResource(R.string.migration_copy_label)) }
                TextButton({ events.onMigrate(false) }) { Text(stringResource(R.string.migration_migrate_label)) }
            }
        })
}

@Composable
private fun FlagCheckbox(flag: MigrationFlag, checked: Boolean, onToggle: (MigrationFlag) -> Unit) {
    Row(Modifier.toggleable(checked, role = Role.Checkbox) { onToggle(flag) },
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null)
        Text(stringResource(flag.label))
    }
}

/** Mihon's label of a flag. */
internal val MigrationFlag.label: Int get() = when (this) {
    MigrationFlag.Chapters -> R.string.migration_flag_chapters_label
    MigrationFlag.Categories -> R.string.migration_flag_categories_label
}
