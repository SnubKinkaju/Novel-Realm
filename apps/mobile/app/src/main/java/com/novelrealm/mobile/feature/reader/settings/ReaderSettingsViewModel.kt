package com.novelrealm.mobile.feature.reader.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * The reading comfort settings of Profile › Reading. The reader tunes the same ones from its own sheet: both go through
 * the same store, so the two screens agree without effort and the account receives the change like any other
 * preference.
 */
class ReaderSettingsViewModel(private val preferencesStore: PreferencesStore) : ViewModel() {

    val uiState: StateFlow<ReaderSettingsUiState> = preferencesStore.state
        .map { ReaderSettingsUiState(it.reader) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ReaderSettingsUiState(preferencesStore.state.value.reader),
        )

    fun onAction(action: ReaderSettingsAction) {
        when (action) {
            is ReaderSettingsAction.Update -> preferencesStore.updateReader(action.transform)
            ReaderSettingsAction.Reset -> preferencesStore.resetReader()
            ReaderSettingsAction.Back -> Unit
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ReaderSettingsViewModel(appContainer().preferencesStore) }
        }
    }
}
