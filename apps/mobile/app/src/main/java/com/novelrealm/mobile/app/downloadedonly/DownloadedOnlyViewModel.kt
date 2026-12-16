package com.novelrealm.mobile.app.downloadedonly

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.preference.settings.BasePreferences
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.StateFlow

/** Whether Mihon's « Téléchargés uniquement » mode is on, which a strip of the app tells, kept as Mihon keeps it. */
class DownloadedOnlyViewModel(private val basePreferences: BasePreferences) : ViewModel() {

    val uiState: StateFlow<Boolean> = basePreferences.downloadedOnly.stateIn(viewModelScope)

    fun onAction(action: DownloadedOnlyAction) {
        when (action) {
            is DownloadedOnlyAction.Change -> basePreferences.downloadedOnly.set(action.enabled)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { DownloadedOnlyViewModel(appContainer().basePreferences) }
        }
    }
}
