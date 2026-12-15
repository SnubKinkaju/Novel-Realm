// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/extension/details/
// ExtensionDetailsViewModel.kt.
// Modified for Novel Realm: the extension is a site the member added, removed at once rather than uninstalled; its
// sources are shown or hidden as the filter of the Sources tab does; the cookies cleared are those of its address,
// which a notice confirms; no incognito mode.
package com.novelrealm.mobile.feature.explore.extensiondetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.sitenetwork.SiteBrowsingStore
import com.novelrealm.mobile.core.data.source.extensions.ExtensionListRepository
import com.novelrealm.mobile.core.data.source.sources.SourceListRepository
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.di.appContainer
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private val COOKIES_CLEARED = UiText.Resource(R.string.explore_extension_cookies_cleared_message)

/** The details of an added extension: its sources to show or hide, its cookies, and its removal. */
class ExtensionDetailsViewModel(
    saved: SavedStateHandle,
    private val extensionListRepository: ExtensionListRepository,
    private val sourceListRepository: SourceListRepository,
    private val browsing: SiteBrowsingStore,
) : ViewModel() {
    private val key = saved.toRoute<ExtensionDetailsRoute>().key
    private val notices = MutableStateFlow<List<NrNotice>>(emptyList())

    val uiState: StateFlow<ExtensionDetailsUiState> = combine(
        extensionListRepository.addedExtensions,
        extensionListRepository.extensions,
        sourceListRepository.sourcesOf(key),
        notices,
    ) { added, extensions, sources, shown ->
        detailsState(key in added, extensions.added.firstOrNull { it.key == key }, sources).copy(notices = shown)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ExtensionDetailsUiState())

    fun onAction(action: ExtensionDetailsAction) {
        when (action) {
            ExtensionDetailsAction.Remove -> extensionListRepository.setAdded(key, added = false)
            is ExtensionDetailsAction.ToggleSource -> sourceListRepository.toggleHidden(action.sourceId)
            is ExtensionDetailsAction.SetAllSources ->
                sourceListRepository.setShown(uiState.value.sources.map { it.source.id }, action.enabled)
            ExtensionDetailsAction.ClearCookies -> clearSiteCookies()
            is ExtensionDetailsAction.NoticeShown -> notices.update { shown -> shown.filterNot { it.id == action.id } }
        }
    }

    private fun clearSiteCookies() {
        val url = uiState.value.extension?.baseUrl ?: return

        browsing.clearCookies(url)
        notices.update { it + NrNotice(UUID.randomUUID().toString(), COOKIES_CLEARED) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                ExtensionDetailsViewModel(createSavedStateHandle(), container.extensionListRepository,
                    container.sourceListRepository, container.siteBrowsingStore)
            }
        }
    }
}
