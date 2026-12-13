package com.novelrealm.mobile.feature.appearance.language

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.language.AppLanguageStore
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The choice of the app's language: it applies at once, without a confirmation, as in Mihon. */
class AppLanguageViewModel(private val store: AppLanguageStore) : ViewModel() {

    private val state = MutableStateFlow(AppLanguageUiState(store.supported, store.chosen()))
    val uiState: StateFlow<AppLanguageUiState> = state.asStateFlow()

    fun onAction(action: AppLanguageAction) {
        when (action) {
            is AppLanguageAction.Choose -> {
                store.choose(action.tag)
                state.update { it.copy(chosen = action.tag) }
            }
            AppLanguageAction.Back -> Unit
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { AppLanguageViewModel(appContainer().appLanguageStore) }
        }
    }
}
