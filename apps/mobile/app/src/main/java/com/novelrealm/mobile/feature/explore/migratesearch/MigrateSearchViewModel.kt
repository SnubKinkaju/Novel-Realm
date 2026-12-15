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
// MigrateSearchViewModel.kt and app/src/main/java/mihon/feature/migration/dialog/MigrateMangaDialog.kt
// (MigrateDialogViewModel).
// Modified for Novel Realm: the novel is an entry of the server's library and the search runs on the target sources
// of the migration through the global search of the app; the pick of a list goes through a store, in place of
// Mihon's bus of events.
package com.novelrealm.mobile.feature.explore.migratesearch

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.migration.move.EditionMove
import com.novelrealm.mobile.core.data.migration.move.EditionMoveRepository
import com.novelrealm.mobile.core.data.migration.move.LibraryEditionRepository
import com.novelrealm.mobile.core.data.migration.move.MoveOptions
import com.novelrealm.mobile.core.data.migration.search.CandidateRepository
import com.novelrealm.mobile.core.data.migration.search.MigrationPick
import com.novelrealm.mobile.core.data.migration.search.MigrationPickStore
import com.novelrealm.mobile.core.data.migration.settings.MigrationPreferencesStore
import com.novelrealm.mobile.core.data.source.catalogue.sourceResult
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.core.ui.error.toUiText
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

/** Mihon's manual search of a migration: the title of the novel on the target sources, in their order. */
class MigrateSearchViewModel(
    private val libraryEditionRepository: LibraryEditionRepository,
    private val candidateRepository: CandidateRepository,
    private val editionMoveRepository: EditionMoveRepository,
    private val migrationPreferencesStore: MigrationPreferencesStore,
    private val migrationPickStore: MigrationPickStore,
    saved: SavedStateHandle,
) : ViewModel() {
    private val route = saved.toRoute<MigrateSearchRoute>()
    private val state = MutableStateFlow(MigrateSearchUiState())
    val uiState: StateFlow<MigrateSearchUiState> = state.asStateFlow()
    private var sources: List<SourceEntry> = emptyList()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val title = libraryEditionRepository.editions().dataOrNull()
                ?.firstOrNull { it.novel.id == route.novelId }?.novel?.title.orEmpty()
            val order = migrationPreferencesStore.sources.value

            sources = candidateRepository.targetSources().map { it.entry }.filter { it.id in order }
                .sortedBy { order.indexOf(it.id) }
            state.update { it.copy(search = it.search.copy(searchQuery = title)) }
            search()
        }

        viewModelScope.launch {
            candidateRepository.hasResultsOnly.collect { only ->
                state.update { it.copy(search = it.search.copy(onlyShowHasResults = only)) }
            }
        }
    }

    fun onAction(action: MigrateSearchAction) {
        when (action) {
            is MigrateSearchAction.Search -> onSearchAction(action.action)
            is MigrateSearchAction.Pick -> pick(action.sourceId, action.novel)
            is MigrateSearchAction.ToggleFlag -> state.update { current ->
                current.copy(target = current.target?.let { target ->
                    target.copy(flags = if (action.flag in target.flags) target.flags - action.flag
                        else target.flags + action.flag)
                })
            }
            is MigrateSearchAction.Migrate -> viewModelScope.launch { migrate(action.copy) }
            MigrateSearchAction.DismissDialog -> state.update { it.copy(target = null) }
        }
    }

    private fun onSearchAction(action: GlobalSearchAction) {
        when (action) {
            is GlobalSearchAction.ChangeQuery -> state.update {
                it.copy(search = it.search.copy(searchQuery = action.query))
            }
            GlobalSearchAction.Search -> search()
            GlobalSearchAction.ToggleHasResults -> candidateRepository.toggleHasResultsOnly()
            is GlobalSearchAction.SetPinnedOnly -> Unit
        }
    }

    private fun search() {
        val query = state.value.search.searchQuery.trim().takeIf { it.isNotEmpty() } ?: return

        searchJob?.cancel()
        state.update { current ->
            val items = sources.map { SourceSearch(it, SearchItemResult.Loading) }

            current.copy(search = current.search.copy(items = items, searchedQuery = query))
        }

        searchJob = viewModelScope.launch {
            sources.forEach { source ->
                launch {
                    val result = sourceResult { candidateRepository.searchSource(source.id, query) }
                        .fold({ SearchItemResult.Success(it) }, { SearchItemResult.Error(it) })

                    found(source, result)
                }
            }
        }
    }

    /** Mihon's order of the manual search: the sources with results first, then the order of the migration. */
    private fun found(source: SourceEntry, result: SearchItemResult) = state.update { current ->
        val items = current.search.items.map { if (it.source.id == source.id) it.copy(result = result) else it }
            .sortedWith(compareBy({ !it.result.hasResults }, { sources.indexOf(it.source) }))

        current.copy(search = current.search.copy(items = items))
    }

    /** From the list, the novel picked becomes its match there; otherwise the dialog of one migration opens on it. */
    private fun pick(sourceId: Long, novel: SNovel) {
        if (route.fromList) {
            migrationPickStore.leave(MigrationPick(route.novelId, sourceId, novel))
            state.update { it.copy(outcome = MigrateSearchOutcome.Picked) }
        } else {
            state.update { it.copy(target = MigrateTarget(sourceId, novel, migrationPreferencesStore.flags.value)) }
        }
    }

    private suspend fun migrate(copy: Boolean) {
        val target = state.value.target?.takeUnless { it.migrating } ?: return

        migrationPreferencesStore.setFlags(target.flags)
        setTarget(target.copy(migrating = true, error = null))

        val candidate = candidateRepository.candidate(target.sourceId, target.novel)
            ?.takeIf { it.chapters.isNotEmpty() }
        val outcome = candidate?.let { editionMoveRepository.move(route.novelId, it, MoveOptions(target.flags, copy)) }

        val error = when (outcome) {
            is EditionMove.Moved -> null
            EditionMove.Unreported -> UiText.Resource(R.string.migration_unreported_message)
            is EditionMove.Failed -> outcome.error.toUiText()
            null -> UiText.Resource(R.string.migration_no_chapters_message)
        }

        if (outcome is EditionMove.Moved) {
            state.update { it.copy(target = null, outcome = MigrateSearchOutcome.Migrated(outcome.entry.novelId)) }
        } else {
            setTarget(target.copy(error = error))
        }
    }

    private fun setTarget(target: MigrateTarget) = state.update { it.copy(target = target) }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                MigrateSearchViewModel(container.libraryEditionRepository, container.candidateRepository,
                    container.editionMoveRepository, container.migrationPreferencesStore, container.migrationPickStore,
                    createSavedStateHandle())
            }
        }
    }
}
