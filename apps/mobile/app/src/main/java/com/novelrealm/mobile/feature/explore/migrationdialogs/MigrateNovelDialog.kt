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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.dialog.NrDialog
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.settingsitem.CheckboxItem
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

private const val VEIL_ALPHA = 0.7f

/** Mihon's dialog of one migration: the data to include, then « Show », « Copy » or « Migrate ». */
@Composable
internal fun MigrateNovelDialog(prompt: MigrateNovelPrompt, events: MigrateNovelEvents, modifier: Modifier = Modifier) {
    if (prompt.migrating) {
        LoadingScreen(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = VEIL_ALPHA)))

        return
    }

    NrDialog(stringResource(R.string.migration_what_to_include_title), events.onDismiss, modifier) {
        Column {
            MigrationFlag.entries.forEach { flag ->
                CheckboxItem(stringResource(flag.label), flag in prompt.flags) { events.onToggle(flag) }
            }
        }

        prompt.error?.let {
            NrText(NrTextRole.Secondary, it, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                NrTextOptions(color = MaterialTheme.colorScheme.error))
        }

        NrButton(NrButtonSpec(stringResource(R.string.migration_migrate_label)), { events.onMigrate(false) },
            Modifier.fillMaxWidth())
        NrButton(NrButtonSpec(stringResource(R.string.migration_copy_label), NrButtonKind.Secondary),
            { events.onMigrate(true) }, Modifier.fillMaxWidth())
        NrButton(NrButtonSpec(stringResource(R.string.common_open_novel), NrButtonKind.Text), {
            events.onDismiss()
            events.onShow()
        }, Modifier.fillMaxWidth())
    }
}

/** Mihon's label of a flag. */
internal val MigrationFlag.label: Int get() = when (this) {
    MigrationFlag.Chapters -> R.string.migration_flag_chapters_label
    MigrationFlag.Categories -> R.string.migration_flag_categories_label
}
