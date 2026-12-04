package com.novelrealm.mobile.app.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.core.data.account.AuthRepository
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.preferences.AppPreferences
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * Whether the user is signed in, which the root of the app switches on, the theme of the preferences, the sign-out,
 * and the notification the user tapped. The session can end away from here too: the network layer ends it on a 401
 * once the token expired. The ViewModel lives as long as the activity, which hands it the taps it receives.
 */
class AppRootViewModel(
    private val authRepository: AuthRepository,
    sessionStore: SessionStore,
    preferencesStore: PreferencesStore,
    private val notificationRepository: NotificationRepository,
) : ViewModel() {

    private val pendingTarget = MutableStateFlow<PushTarget?>(null)

    val uiState: StateFlow<AppRootUiState> =
        combine(sessionStore.isAuthenticated, preferencesStore.state, pendingTarget, ::rootState)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = rootState(sessionStore.isAuthenticated.value, preferencesStore.state.value, null),
            )

    fun onAction(action: AppRootAction) {
        when (action) {
            AppRootAction.SignOut -> viewModelScope.launch { authRepository.logout() }
            is AppRootAction.OpenNotification -> pendingTarget.value = action.target
            is AppRootAction.NotificationOpened -> opened(action.target)
        }
    }

    private fun opened(target: PushTarget) {
        pendingTarget.update { pending -> pending.takeUnless { it == target } }
        viewModelScope.launch { notificationRepository.markRead(target.notificationId) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                AppRootViewModel(
                    authRepository = container.authRepository,
                    sessionStore = container.sessionStore,
                    preferencesStore = container.preferencesStore,
                    notificationRepository = container.notificationRepository,
                )
            }
        }
    }
}

private fun rootState(isSignedIn: Boolean, preferences: AppPreferences, pendingTarget: PushTarget?) = AppRootUiState(
    isSignedIn = isSignedIn,
    themeMode = preferences.themeMode,
    accent = preferences.accent,
    pendingTarget = pendingTarget,
)
