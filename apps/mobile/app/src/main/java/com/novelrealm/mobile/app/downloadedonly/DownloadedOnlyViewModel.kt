package com.novelrealm.mobile.app.downloadedonly

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Whether Mihon's « Téléchargés uniquement » mode is on, which a strip of the app tells. */
class DownloadedOnlyViewModel(private val settingsStore: DownloadSettingsStore) : ViewModel() {

    val uiState: StateFlow<Boolean> = settingsStore.settings.map { it.downloadedOnly }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsStore.settings.value.downloadedOnly)

    fun onAction(action: DownloadedOnlyAction) {
        when (action) {
            is DownloadedOnlyAction.Change -> settingsStore.update { it.copy(downloadedOnly = action.enabled) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { DownloadedOnlyViewModel(appContainer().downloadSettingsStore) }
        }
    }
}
