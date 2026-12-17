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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.dialog.NrDialog
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgress

@Composable
internal fun MigrateAllDialog(prompt: MigrateAllPrompt, onMigrate: () -> Unit, onDismiss: () -> Unit,
    modifier: Modifier = Modifier) {
    val title = if (prompt.copy) R.plurals.migration_copy_title else R.plurals.migration_migrate_title
    val label = if (prompt.copy) R.string.migration_copy_label else R.string.migration_migrate_label
    val skipped = if (prompt.skipped > 0) {
        pluralStringResource(R.plurals.migration_skipped_message, prompt.skipped, prompt.skipped)
    } else ""

    NrConfirmDialog(NrConfirmation(pluralStringResource(title, prompt.total, prompt.total), skipped,
        stringResource(label)), NrConfirmEvents(onMigrate, onDismiss), modifier)
}

@Composable
internal fun MigrationProgressDialog(progress: Float, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    NrDialog(stringResource(R.string.migration_list_title), null, modifier) {
        if (progress.isNaN()) {
            NrProgress()
        } else {
            val animated by animateFloatAsState(progress, ProgressIndicatorDefaults.ProgressAnimationSpec,
                label = "migration_progress")

            NrProgress(progress = { animated }, modifier = Modifier.fillMaxWidth())
        }

        NrButton(NrButtonSpec(stringResource(R.string.common_cancel), NrButtonKind.Text), onCancel,
            Modifier.fillMaxWidth())
    }
}

@Composable
internal fun MigrationExitDialog(onExit: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    NrConfirmDialog(NrConfirmation(stringResource(R.string.migration_exit_title), "",
        stringResource(R.string.migration_stop_label), destructive = true),
        NrConfirmEvents(onExit, onDismiss), modifier)
}
