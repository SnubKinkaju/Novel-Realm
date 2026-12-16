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
// (MigrationConfigViewModel) and MigrationConfigScreenSheet.kt (the preferences it changes).
// Modified for Novel Realm: the sources are those of the added extensions; the options of the sheet go through the
// ViewModel to the preferences of the migration.
package com.novelrealm.mobile.feature.explore.migrationconfig

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.migration.search.CandidateRepository
import com.novelrealm.mobile.core.data.migration.settings.MigrationSearchSettings
import com.novelrealm.mobile.core.preference.settings.SourcePreferences
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Mihon's choice of the target sources: which are searched and in which order, saved as soon as changed. */
class MigrationConfigViewModel(
    private val candidateRepository: CandidateRepository,
    private val preferences: SourcePreferences,
) : ViewModel() {
    private val state = MutableStateFlow(MigrationConfigUiState(flags = preferences.migrationFlags.get(),
        search = preferences.searchSettings()))
    val uiState: StateFlow<MigrationConfigUiState> = state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun onAction(action: MigrationConfigAction) {
        when (action) {
            is MigrationConfigAction.ToggleSource -> updateSources { sources ->
                sources.map { if (it.id == action.sourceId) it.copy(selected = !it.selected) else it }
            }
            is MigrationConfigAction.Select -> updateSources { sources ->
                sources.map { it.copy(selected = action.selection.selects(it.source)) }
            }
            is MigrationConfigAction.Reorder -> updateSources { sources ->
                val selected = sources.filter { it.selected }.toMutableList()

                selected.add(action.to, selected.removeAt(action.from))
                selected + sources.filterNot { it.selected }
            }
            MigrationConfigAction.SaveSources -> saveSources(state.value.sources)
            is MigrationConfigAction.ToggleFlag -> {
                val flags = state.value.flags
                val changed = if (action.flag in flags) flags - action.flag else flags + action.flag

                preferences.migrationFlags.set(changed)
                state.update { it.copy(flags = changed) }
            }
            is MigrationConfigAction.ChangeSearch -> {
                preferences.setSearchSettings(action.settings)
                state.update { it.copy(search = action.settings) }
            }
        }
    }

    private suspend fun load() {
        val saved = preferences.migrationSources.get()
        val targets = candidateRepository.targetSources()
        val anyPinned = targets.any { it.entry.pinned }
        val sources = targets.map { MigrationSource(it, it.selectedFirst(saved, anyPinned)) }
            .sortedWith(compareBy({ !it.selected }, { saved.indexOf(it.id) },
                { "${it.source.entry.name} (${it.source.entry.lang})" }))

        state.update { it.copy(isLoading = false, sources = sources) }
    }

    /** Applies [change] to the sources, orders them as Mihon does and saves the selected ones. */
    private fun updateSources(change: (List<MigrationSource>) -> List<MigrationSource>) {
        val sources = change(state.value.sources).ordered()

        state.update { it.copy(sources = sources) }
        saveSources(sources)
    }

    private fun saveSources(sources: List<MigrationSource>) =
        preferences.migrationSources.set(sources.filter { it.selected }.map { it.id })

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                MigrationConfigViewModel(container.candidateRepository, container.sourcePreferences)
            }
        }
    }
}

/** Mihon's options of the migration sheet, four preferences of their own. */
internal fun SourcePreferences.searchSettings() = MigrationSearchSettings(migrationHideUnmatched.get(),
    migrationHideWithoutUpdates.get(), migrationDeepSearchMode.get(), migrationPrioritizeByChapters.get())

private fun SourcePreferences.setSearchSettings(settings: MigrationSearchSettings) {
    migrationHideUnmatched.set(settings.hideUnmatched)
    migrationHideWithoutUpdates.set(settings.hideWithoutUpdates)
    migrationDeepSearchMode.set(settings.deepSearch)
    migrationPrioritizeByChapters.set(settings.prioritizeByChapters)
}
