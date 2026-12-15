// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/feature/migration/config/MigrationConfigScreen.kt
// (MigrationConfigViewModel.State, SelectionConfig, MigrationSource and the order of the sources).
// Modified for Novel Realm: a hidden source of Explorer is Mihon's disabled source.
package com.novelrealm.mobile.feature.explore.migrationconfig

import com.novelrealm.mobile.core.data.migration.search.TargetSource
import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.data.migration.settings.MigrationSearchSettings

/** What the sheet of the options closes on, and what it leads to: the list with the words added to every search. */
internal data class MigrationSheetEvents(val onDismiss: () -> Unit, val onStart: (extraQuery: String) -> Unit)

enum class SourceSelection { All, None, Enabled, Pinned }

/** A source a migration may search, and whether the member chose it. */
data class MigrationSource(val source: TargetSource, val selected: Boolean) {
    val id: Long get() = source.entry.id
}

data class MigrationConfigUiState(
    val isLoading: Boolean = true,
    val sources: List<MigrationSource> = emptyList(),
    val flags: Set<MigrationFlag> = MigrationFlag.entries.toSet(),
    val search: MigrationSearchSettings = MigrationSearchSettings(),
) {
    val selected: List<MigrationSource> get() = sources.filter { it.selected }

    val available: List<MigrationSource> get() = sources.filterNot { it.selected }

    /** Whether the sources are of several languages, so that each row shows its own. */
    val showLanguage: Boolean get() = sources.distinctBy { it.source.entry.lang }.size > 1
}

/** Mihon's order: the selected sources first in the order chosen, then by name and language. */
internal fun List<MigrationSource>.ordered(): List<MigrationSource> {
    val chosen = filter { it.selected }.map { it.id }

    return sortedWith(compareBy({ !it.selected }, { chosen.indexOf(it.id) },
        { "${it.source.entry.name} (${it.source.entry.lang})" }))
}

/** Whether [source] is selected by [selection]. */
internal fun SourceSelection.selects(source: TargetSource): Boolean = when (this) {
    SourceSelection.All -> true
    SourceSelection.None -> false
    SourceSelection.Enabled -> !source.hidden
    SourceSelection.Pinned -> source.entry.pinned
}

/** Mihon's first choice: the sources saved last, else the pinned ones, else those not hidden. */
internal fun TargetSource.selectedFirst(saved: List<Long>, anyPinned: Boolean): Boolean = when {
    saved.isNotEmpty() -> entry.id in saved
    anyPinned -> entry.pinned
    else -> !hidden
}
