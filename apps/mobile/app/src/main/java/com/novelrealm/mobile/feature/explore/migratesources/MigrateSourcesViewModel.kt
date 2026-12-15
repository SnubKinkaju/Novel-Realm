// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/migration/sources/
// MigrateSourceViewModel.kt.
// Modified for Novel Realm: the counts come from the editions of the server's library, grouped by the key of their
// site, and the names from the index of the extensions; an error shows in the tab rather than in a toast.
package com.novelrealm.mobile.feature.explore.migratesources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.LibraryNovelEditionResponse
import com.novelrealm.mobile.core.data.migration.move.LibraryEditionRepository
import com.novelrealm.mobile.core.data.migration.settings.MigrationPreferencesStore
import com.novelrealm.mobile.core.data.migration.settings.MigrationSortDirection
import com.novelrealm.mobile.core.data.migration.settings.MigrationSortMode
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.index.ExtensionIndexRepository
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The library as the server answered it: its editions, or why it did not. */
private data class LibraryEditions(
    val editions: List<LibraryNovelEditionResponse>? = null,
    val error: ApiResult.Error? = null,
)

/** Mihon's Migrate tab: the sources of the library with the count of their novels, in the order the member chose. */
class MigrateSourcesViewModel(
    private val libraryEditionRepository: LibraryEditionRepository,
    extensionIndexRepository: ExtensionIndexRepository,
    sourcePreferencesStore: SourcePreferencesStore,
    private val migrationPreferencesStore: MigrationPreferencesStore,
) : ViewModel() {
    private val library = MutableStateFlow(LibraryEditions())
    private val settings = combine(migrationPreferencesStore.sortMode, migrationPreferencesStore.sortDirection, ::Pair)

    val uiState: StateFlow<MigrateSourcesUiState> = combine(library, extensionIndexRepository.catalog,
        sourcePreferencesStore.addedExtensions, settings) { read, catalog, added, (mode, direction) ->
        MigrateSourcesUiState(isLoading = read.editions == null && read.error == null,
            items = read.editions.orEmpty().sources(catalog, added).sortedFor(mode, direction),
            sortMode = mode, sortDirection = direction, error = read.error?.toUiText())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MigrateSourcesUiState())

    init {
        viewModelScope.launch {
            if (extensionIndexRepository.catalog.value == ExtensionCatalog.EMPTY) extensionIndexRepository.load()
        }

        load()
    }

    fun onAction(action: MigrateSourcesAction) {
        when (action) {
            MigrateSourcesAction.Refresh -> load()
            MigrateSourcesAction.ToggleSortMode -> migrationPreferencesStore.setSortMode(
                if (uiState.value.sortMode == MigrationSortMode.Alphabetical) MigrationSortMode.Total
                else MigrationSortMode.Alphabetical)
            MigrateSourcesAction.ToggleSortDirection -> migrationPreferencesStore.setSortDirection(
                if (uiState.value.sortDirection == MigrationSortDirection.Ascending) MigrationSortDirection.Descending
                else MigrationSortDirection.Ascending)
        }
    }

    private fun load() {
        viewModelScope.launch {
            val read = when (val result = libraryEditionRepository.editions()) {
                is ApiResult.Success -> LibraryEditions(editions = result.data)
                is ApiResult.Error -> LibraryEditions(editions = library.value.editions, error = result)
            }

            library.update { read }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                MigrateSourcesViewModel(container.libraryEditionRepository, container.extensionIndexRepository,
                    container.sourcePreferencesStore, container.migrationPreferencesStore)
            }
        }
    }
}

/** The editions grouped by the site of their source, named by the index when it lists the site. */
private fun List<LibraryNovelEditionResponse>.sources(catalog: ExtensionCatalog, added: Set<String>):
    List<LibrarySource> =
    groupBy { it.edition.source }.map { (key, novels) ->
        val site = catalog.sites.firstOrNull { it.key == key }

        LibrarySource(key, site?.name ?: key, site?.language.orEmpty(), key in added, novels.size, catalog.icons[key])
    }
