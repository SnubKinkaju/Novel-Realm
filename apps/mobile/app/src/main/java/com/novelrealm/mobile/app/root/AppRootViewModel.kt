package com.novelrealm.mobile.app.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.account.AuthRepository
import com.novelrealm.mobile.core.data.preferences.AppPreferences
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * Whether the user is signed in, which the root of the app switches on, the theme of the preferences, and the
 * sign-out. The session can end away from here too: the network layer ends it on a 401 once the token expired.
 */
class AppRootViewModel(
    private val authRepository: AuthRepository,
    sessionStore: SessionStore,
    preferencesStore: PreferencesStore,
) : ViewModel() {

    val uiState: StateFlow<AppRootUiState> = combine(sessionStore.isAuthenticated, preferencesStore.state, ::rootState)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = rootState(sessionStore.isAuthenticated.value, preferencesStore.state.value),
        )

    fun onAction(action: AppRootAction) {
        when (action) {
            AppRootAction.SignOut -> viewModelScope.launch { authRepository.logout() }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                AppRootViewModel(container.authRepository, container.sessionStore, container.preferencesStore)
            }
        }
    }
}

private fun rootState(isSignedIn: Boolean, preferences: AppPreferences) =
    AppRootUiState(isSignedIn = isSignedIn, themeMode = preferences.themeMode, accent = preferences.accent)
