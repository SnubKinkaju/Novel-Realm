// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/feature/migration/list/components/
// MigrationMangaDialog.kt, MigrationProgressDialog.kt and MigrationExitDialog.kt.
// Modified for Novel Realm: the words of a novel rather than of an entry.
package com.novelrealm.mobile.feature.explore.migrationdialogs

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import com.novelrealm.mobile.R

@Composable
internal fun MigrateAllDialog(prompt: MigrateAllPrompt, onMigrate: () -> Unit, onDismiss: () -> Unit,
    modifier: Modifier = Modifier) {
    AlertDialog(onDismissRequest = onDismiss, modifier = modifier,
        title = {
            Text(pluralStringResource(if (prompt.copy) R.plurals.migration_copy_title
                else R.plurals.migration_migrate_title, prompt.total, prompt.total))
        },
        text = {
            if (prompt.skipped > 0) {
                Text(pluralStringResource(R.plurals.migration_skipped_message, prompt.skipped, prompt.skipped))
            }
        },
        confirmButton = {
            TextButton(onMigrate) {
                Text(stringResource(if (prompt.copy) R.string.migration_copy_label
                    else R.string.migration_migrate_label))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}

@Composable
internal fun MigrationProgressDialog(progress: Float, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    AlertDialog(onDismissRequest = {}, modifier = modifier,
        confirmButton = { TextButton(onCancel) { Text(stringResource(R.string.common_cancel)) } },
        text = {
            if (!progress.isNaN()) {
                val animated by animateFloatAsState(progress, ProgressIndicatorDefaults.ProgressAnimationSpec,
                    label = "migration_progress")

                LinearProgressIndicator(progress = { animated })
            }
        },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false))
}

@Composable
internal fun MigrationExitDialog(onExit: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AlertDialog(onDismissRequest = onDismiss, modifier = modifier,
        title = { Text(stringResource(R.string.migration_exit_title)) },
        confirmButton = { TextButton(onExit) { Text(stringResource(R.string.migration_stop_label)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}
