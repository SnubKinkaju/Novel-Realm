// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.download.DownloadQueue
import com.novelrealm.mobile.core.data.download.DownloadRepository
import com.novelrealm.mobile.core.data.download.DownloadSettings
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.core.data.offline.StorageSpace
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class DownloadSettingsUiState(val settings: DownloadSettings = DownloadSettings(),
    val space: StorageSpace? = null, val queue: DownloadQueue = DownloadQueue())

internal sealed interface DownloadSettingsAction {
    data object Refresh : DownloadSettingsAction
    data class Change(val settings: DownloadSettings) : DownloadSettingsAction
    data object DeleteAll : DownloadSettingsAction
}

/** The settings of the downloads, as Mihon's download settings, the space they take on the storage, and the queue. */
internal class DownloadSettingsViewModel(private val downloadRepository: DownloadRepository,
    private val settingsStore: DownloadSettingsStore) : ViewModel() {
    private val space = MutableStateFlow<StorageSpace?>(null)

    val uiState: StateFlow<DownloadSettingsUiState> = combine(settingsStore.settings, space,
        downloadRepository.queue, ::DownloadSettingsUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, DownloadSettingsUiState())

    fun onAction(action: DownloadSettingsAction) {
        when (action) {
            DownloadSettingsAction.Refresh -> measure()
            is DownloadSettingsAction.Change -> settingsStore.update { action.settings }
            DownloadSettingsAction.DeleteAll -> viewModelScope.launch {
                downloadRepository.deleteAll().join()
                measure()
            }
        }
    }

    private fun measure() {
        viewModelScope.launch { space.value = downloadRepository.space() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                DownloadSettingsViewModel(container.downloadRepository, container.downloadSettingsStore)
            }
        }
    }
}
