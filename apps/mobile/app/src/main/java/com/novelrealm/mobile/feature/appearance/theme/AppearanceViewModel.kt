package com.novelrealm.mobile.feature.appearance.theme

import androidx.lifecycle.ViewModel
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

/** The theme mode and the accent of the app: the root theme observes the same store, so a choice applies at once. */
class AppearanceViewModel(private val preferencesStore: PreferencesStore) : ViewModel() {

    val uiState: StateFlow<AppearanceUiState> = preferencesStore.state
        .map { it.toAppearanceUiState() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = preferencesStore.state.value.toAppearanceUiState(),
        )

    fun onAction(action: AppearanceAction) {
        when (action) {
            is AppearanceAction.SelectThemeMode -> preferencesStore.setThemeMode(action.mode)
            is AppearanceAction.SelectDateFormat -> preferencesStore.dateFormat = action.format
            is AppearanceAction.SelectAccent -> preferencesStore.setAccent(action.accent)
            is AppearanceAction.SelectAppTheme -> preferencesStore.setTheme(action.theme)
            is AppearanceAction.SetPureBlack -> preferencesStore.setTheme(pureBlack = action.enabled)
            // The screen handles it.
            AppearanceAction.Back -> Unit
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { AppearanceViewModel(appContainer().preferencesStore) }
        }
    }
}
