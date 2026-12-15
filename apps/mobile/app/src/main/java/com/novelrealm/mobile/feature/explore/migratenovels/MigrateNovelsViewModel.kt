// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/migration/manga/
// MigrateMangaViewModel.kt.
// Modified for Novel Realm: the novels are those of the server's library whose edition is on the site, read again on
// each return to the screen as Mihon's list follows its database; an error shows on the screen rather than in a toast.
package com.novelrealm.mobile.feature.explore.migratenovels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.migration.move.LibraryEditionRepository
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.index.ExtensionIndexRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Mihon's novels of a source to migrate: the novels of the library on the site, by title, and those selected. */
class MigrateNovelsViewModel(
    private val libraryEditionRepository: LibraryEditionRepository,
    private val extensionIndexRepository: ExtensionIndexRepository,
    saved: SavedStateHandle,
) : ViewModel() {
    private val siteKey = saved.toRoute<MigrateNovelsRoute>().siteKey
    private val state = MutableStateFlow(MigrateNovelsUiState(sourceName = siteKey))
    val uiState: StateFlow<MigrateNovelsUiState> = state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun onAction(action: MigrateNovelsAction) {
        when (action) {
            is MigrateNovelsAction.ToggleSelection -> state.update { current ->
                val selected = action.novelId in current.selection

                current.copy(selection = if (selected) current.selection - action.novelId
                    else current.selection + action.novelId)
            }
            MigrateNovelsAction.ClearSelection -> state.update { it.copy(selection = emptySet()) }
            MigrateNovelsAction.Reload -> {
                state.update { if (it.error == null) it else it.copy(isLoading = true, error = null) }
                viewModelScope.launch { load() }
            }
        }
    }

    private suspend fun load() {
        if (extensionIndexRepository.catalog.value == ExtensionCatalog.EMPTY) extensionIndexRepository.load()

        val name = extensionIndexRepository.catalog.value.sites.firstOrNull { it.key == siteKey }?.name ?: siteKey

        when (val result = libraryEditionRepository.editions()) {
            is ApiResult.Success -> state.update { current ->
                val novels = result.data.filter { it.edition.source == siteKey }
                    .map { MigratableNovel(it.novel.id, it.novel.title, it.novel.coverImageUrl) }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })

                current.copy(isLoading = false, sourceName = name, novels = novels,
                    selection = current.selection.filterTo(HashSet()) { id -> novels.any { it.id == id } })
            }
            is ApiResult.Error -> state.update {
                it.copy(isLoading = false, sourceName = name, error = result.toUiText())
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                MigrateNovelsViewModel(container.libraryEditionRepository, container.extensionIndexRepository,
                    createSavedStateHandle())
            }
        }
    }
}
