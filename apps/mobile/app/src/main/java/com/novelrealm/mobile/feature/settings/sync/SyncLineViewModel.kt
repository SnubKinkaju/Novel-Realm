package com.novelrealm.mobile.feature.settings.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.syncstatus.SyncStatusRepository
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The state of the sync of the open profile, as the Settings show it in one line. */
internal class SyncLineViewModel(private val statusRepository: SyncStatusRepository) : ViewModel() {

    val uiState: StateFlow<SyncLineUiState> = statusRepository.status()
        .map { SyncLineUiState(it.signedIn, it.lastSyncAt, it.pending, it.refused, it.failing) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SyncLineUiState())

    fun onAction(action: SyncLineAction) {
        when (action) {
            SyncLineAction.SyncNow -> statusRepository.syncNow()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { SyncLineViewModel(appContainer().sync.status) }
        }
    }
}
