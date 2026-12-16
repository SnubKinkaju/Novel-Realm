// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/migration/search/
// MigrateSearchViewModel.kt.
// Modified for Novel Realm: the search of SearchViewModel kept here, on the target sources of the migration; the novel
// picked either goes back to the migration list under it, or opens the dialog of one migration, which moves it here.
package com.novelrealm.mobile.feature.explore.migratesearch

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.migration.migrate.MigrationNovels
import com.novelrealm.mobile.core.data.migration.search.CandidateRepository
import com.novelrealm.mobile.core.data.migration.search.MigrationPick
import com.novelrealm.mobile.core.data.migration.search.MigrationPickStore
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novellookup.toSNovel
import com.novelrealm.mobile.core.data.source.catalogue.sourceResult
import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import com.novelrealm.mobile.core.preference.settings.SourcePreferences
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.explore.globalsearch.GlobalSearchAction
import com.novelrealm.mobile.feature.explore.globalsearch.SearchItemResult
import com.novelrealm.mobile.feature.explore.globalsearch.SourceSearch
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Mihon's manual search of a migration: the target sources searched for the title of the novel, or the member's. */
class MigrateSearchViewModel(
    private val candidateRepository: CandidateRepository,
    private val migrationNovels: MigrationNovels,
    private val preferences: SourcePreferences,
    private val migrationPickStore: MigrationPickStore,
    saved: SavedStateHandle,
) : ViewModel() {
    private val route = saved.toRoute<MigrateSearchRoute>()
    private val state = MutableStateFlow(MigrateSearchUiState())
    val uiState: StateFlow<MigrateSearchUiState> = state.asStateFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            candidateRepository.hasResultsOnly.collect { only ->
                state.update { it.copy(search = it.search.copy(onlyShowHasResults = only)) }
            }
        }

        viewModelScope.launch {
            val novel = migrationNovels.novel(route.novelId)

            state.update {
                it.copy(search = it.search.copy(searchQuery = novel?.title.orEmpty(), currentSourceId = novel?.source))
            }

            search()
        }
    }

    fun onAction(action: MigrateSearchAction) {
        when (action) {
            is MigrateSearchAction.Search -> onSearch(action.action)
            is MigrateSearchAction.Pick -> pick(action.novel)
            is MigrateSearchAction.ToggleFlag -> state.update { current ->
                val target = current.target ?: return@update current
                val flags = if (action.flag in target.flags) target.flags - action.flag else target.flags + action.flag

                preferences.migrationFlags.set(flags)
                current.copy(target = target.copy(flags = flags))
            }
            is MigrateSearchAction.Migrate -> migrate(action.copy)
            MigrateSearchAction.DismissDialog -> state.update { it.copy(target = null) }
        }
    }

    private fun onSearch(action: GlobalSearchAction) {
        when (action) {
            is GlobalSearchAction.ChangeQuery ->
                state.update { it.copy(search = it.search.copy(searchQuery = action.query)) }
            GlobalSearchAction.Search -> search()
            is GlobalSearchAction.SetPinnedOnly -> Unit
            GlobalSearchAction.ToggleHasResults -> candidateRepository.toggleHasResultsOnly()
        }
    }

    private fun pick(novel: Novel) {
        if (route.fromList) {
            migrationPickStore.leave(MigrationPick(route.novelId, novel.source, novel.toSNovel()))
            state.update { it.copy(outcome = MigrateSearchOutcome.Picked) }
        } else {
            state.update { it.copy(target = MigrateTarget(novel, preferences.migrationFlags.get())) }
        }
    }

    private fun migrate(copy: Boolean) {
        val target = state.value.target?.takeUnless { it.migrating } ?: return

        state.update { it.copy(target = target.copy(migrating = true, error = null)) }
        viewModelScope.launch {
            val current = migrationNovels.novel(route.novelId) ?: return@launch
            val error = migrationNovels.migrateNovel.move(current, target.novel, copy)

            state.update {
                if (error == null) it.copy(target = null, outcome = MigrateSearchOutcome.Migrated(target.novel.id))
                else it.copy(target = target.copy(migrating = false, error = error))
            }
        }
    }

    /** Mihon's search of the sources of the migration, in the order the member gave them. */
    private fun search() {
        val query = state.value.search.searchQuery.trim().takeIf { it.isNotEmpty() } ?: return

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val sources = migrationSources()

            state.update { current ->
                current.copy(search = current.search.copy(searchedQuery = query,
                    items = sources.map { SourceSearch(it, SearchItemResult.Loading) }))
            }

            sources.forEach { source -> launch { searchSource(source, query) } }
        }
    }

    private suspend fun migrationSources(): List<SourceEntry> {
        val chosen = preferences.migrationSources.get()
        val targets = candidateRepository.targetSources()
        val picked = targets.filter { it.entry.id in chosen }.sortedBy { chosen.indexOf(it.entry.id) }

        return picked.ifEmpty { targets.filterNot { it.hidden } }.map { it.entry }
    }

    private suspend fun searchSource(source: SourceEntry, query: String) {
        val result = sourceResult { candidateRepository.searchSource(source.id, query) }
            .fold({ novels -> SearchItemResult.Success(novels.map { MutableStateFlow(it).asStateFlow() }) },
                { SearchItemResult.Error(it) })

        state.update { current ->
            val items = current.search.items.map { if (it.source.id == source.id) it.copy(result = result) else it }
                .sortedBy { !it.result.hasResults }

            current.copy(search = current.search.copy(items = items))
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                MigrateSearchViewModel(container.candidateRepository, container.migrations,
                    container.sourcePreferences, container.migrationPickStore, createSavedStateHandle())
            }
        }
    }
}
