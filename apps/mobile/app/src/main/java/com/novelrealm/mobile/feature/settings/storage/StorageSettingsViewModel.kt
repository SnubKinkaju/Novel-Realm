// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the data group of app/src/main/java/eu/kanade/presentation/more/settings/
// screen/SettingsDataScreen.kt (the storage gauge, the chapter cache's size, its clearing and its clearing at launch).
// Modified for Novel Realm: a view model over StorageRepository; the deletion of every download, which Mihon leaves to
// the file manager, beside them.
package com.novelrealm.mobile.feature.settings.storage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.download.storage.StorageRepository
import com.novelrealm.mobile.core.data.download.storage.StorageUsage
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.di.appContainer
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class StorageSettingsViewModel(
    private val storageRepository: StorageRepository,
    private val libraryPreferences: LibraryPreferences,
) : ViewModel() {

    private val usage = MutableStateFlow<StorageUsage?>(null)
    private val notices = MutableStateFlow<List<NrNotice>>(emptyList())

    val uiState: StateFlow<StorageSettingsUiState> = combine(
        usage,
        libraryPreferences.autoClearChapterCache.changes(),
        notices,
        ::StorageSettingsUiState,
    ).stateIn(viewModelScope, SharingStarted.Eagerly, StorageSettingsUiState())

    init {
        // The count of the downloads waits for the scan of their folder, which the first measure may come before
        viewModelScope.launch { storageRepository.changes.collect { measure() } }
    }

    fun onAction(action: StorageSettingsAction) {
        when (action) {
            StorageSettingsAction.Refresh -> measure()
            StorageSettingsAction.DeleteAllDownloads -> viewModelScope.launch {
                storageRepository.deleteAllDownloads()
                usage.value = storageRepository.usage()
            }
            StorageSettingsAction.ClearChapterCache -> viewModelScope.launch {
                clearChapterCache()
            }
            is StorageSettingsAction.SetAutoClearChapterCache -> libraryPreferences.autoClearChapterCache.set(action.on)
            is StorageSettingsAction.NoticeShown -> notices.update { shown -> shown.filterNot { it.id == action.id } }
        }
    }

    private suspend fun clearChapterCache() {
        val message = try {
            val deleted = storageRepository.clearChapterCache()

            usage.value = storageRepository.usage()
            UiText.Plural(R.plurals.settings_chapter_cache_cleared_message, deleted)
        } catch (_: IOException) {
            UiText.Resource(R.string.settings_clear_failed_message)
        } catch (_: SecurityException) {
            UiText.Resource(R.string.settings_clear_failed_message)
        }

        notify(message)
    }

    private fun measure() {
        viewModelScope.launch { usage.value = storageRepository.usage() }
    }

    private fun notify(message: UiText) {
        notices.update { it + NrNotice(UUID.randomUUID().toString(), message) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                StorageSettingsViewModel(container.downloads.storage, container.libraryPreferences)
            }
        }
    }
}
