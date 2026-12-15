// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/SourcesViewModel.kt.
// Modified for Novel Realm: one onAction entry, and no event channel: the sources come from the preferences and the
// registry, which do not fail.
package com.novelrealm.mobile.feature.explore.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import com.novelrealm.mobile.core.data.source.sources.SourceListRepository
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The Sources tab of Explorer: the sources of the added extensions, grouped as in Mihon. */
class SourcesViewModel(private val sourceListRepository: SourceListRepository) : ViewModel() {
    private val options = MutableStateFlow<SourceEntry?>(null)

    val uiState: StateFlow<SourcesUiState> = combine(sourceListRepository.enabledSources,
        sourceListRepository.hasSources, options) { sources, anyAdded, open ->
        SourcesUiState(sourceItems(sources), isLoading = false, options = open, anyAdded = anyAdded)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SourcesUiState())

    fun onAction(action: SourcesAction) {
        when (action) {
            is SourcesAction.ShowOptions -> options.value = action.source
            SourcesAction.CloseOptions -> options.value = null
            is SourcesAction.TogglePin -> sourceListRepository.togglePin(action.sourceId)
            is SourcesAction.Hide -> {
                sourceListRepository.toggleHidden(action.sourceId)
                options.value = null
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { SourcesViewModel(appContainer().sourceListRepository) }
        }
    }
}
