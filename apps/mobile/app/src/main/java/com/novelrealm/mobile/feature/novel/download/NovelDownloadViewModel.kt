package com.novelrealm.mobile.feature.novel.download

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.download.DownloadRepository
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The downloads of the chapters of one novel, as the novel page shows and changes them. */
class NovelDownloadViewModel(
    private val novelId: Long,
    private val downloadRepository: DownloadRepository,
    settingsStore: DownloadSettingsStore,
) : ViewModel() {

    val uiState: StateFlow<NovelDownloadUiState> = combine(
        downloadRepository.statuses(novelId),
        settingsStore.settings,
    ) { statuses, settings -> NovelDownloadUiState(statuses, settings.downloadedOnly) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, NovelDownloadUiState())

    fun onAction(action: NovelDownloadAction) {
        when (action) {
            is NovelDownloadAction.Queue -> downloadRepository.enqueue(action.request, action.first)
            is NovelDownloadAction.Cancel -> downloadRepository.cancel(action.chapterIds)
            is NovelDownloadAction.Delete -> downloadRepository.delete(novelId, action.chapterIds)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                NovelDownloadViewModel(
                    novelId = createSavedStateHandle().toRoute<NovelDetailRoute>().novelId,
                    downloadRepository = container.downloadRepository,
                    settingsStore = container.downloadSettingsStore,
                )
            }
        }
    }
}
