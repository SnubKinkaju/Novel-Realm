package com.novelrealm.mobile.app.downloadedonly

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.preference.settings.BasePreferences
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AppModes(val downloadedOnly: Boolean, val privateReading: Boolean)

/** The two device settings that show a persistent strip outside the reader. */
class DownloadedOnlyViewModel(private val basePreferences: BasePreferences) : ViewModel() {

    val uiState: StateFlow<AppModes> = combine(
        basePreferences.downloadedOnly.changes(), basePreferences.incognitoMode.changes(), ::AppModes,
    ).stateIn(viewModelScope, SharingStarted.Eagerly,
        AppModes(basePreferences.downloadedOnly.get(), basePreferences.incognitoMode.get()))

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
