package com.novelrealm.mobile.feature.library.download

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.download.DownloadRepository
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The downloads of the library: what its covers count, and its filter and mode of downloaded novels. */
class LibraryDownloadViewModel(
    downloadRepository: DownloadRepository,
    private val settingsStore: DownloadSettingsStore,
) : ViewModel() {

    val uiState: StateFlow<LibraryDownloadUiState> = combine(downloadRepository.downloaded, settingsStore.settings) {
            downloaded, settings ->
        LibraryDownloadUiState(downloaded.mapValues { it.value.size }, settings.libraryFilter, settings.downloadedOnly)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LibraryDownloadUiState())

    fun onAction(action: LibraryDownloadAction) {
        when (action) {
            is LibraryDownloadAction.Filter -> settingsStore.update { it.copy(libraryFilter = action.filter) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                LibraryDownloadViewModel(container.downloadRepository, container.downloadSettingsStore)
            }
        }
    }
}
