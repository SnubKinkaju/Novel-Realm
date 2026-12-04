package com.novelrealm.mobile.feature.profile.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The hub refreshes each time it is shown, so that it shows what the edit screen saved. */
class ProfileViewModel(
    private val userRepository: UserRepository,
    private val preferencesStore: PreferencesStore,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(ProfileUiState(preferences = preferencesStore.state.value))
    val uiState: StateFlow<ProfileUiState> = combine(mutableUiState, preferencesStore.state) { state, preferences ->
        state.copy(preferences = preferences)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), mutableUiState.value)

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.Refresh -> refresh()
            // The screen handles them.
            is ProfileAction.Open, ProfileAction.Logout -> Unit
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            mutableUiState.update { it.refreshing() }

            val statsRequest = async { userRepository.getMyStats() }

            when (val account = userRepository.getMe()) {
                is ApiResult.Success -> {
                    // The settings saved on the account, from the web as well, prevail over those of the device.
                    preferencesStore.hydrateFromRemote(account.data.preferences)

                    val stats = statsRequest.await().dataOrNull()
                    mutableUiState.update { it.withAccount(account.data, stats) }
                }
                is ApiResult.Error -> mutableUiState.update { it.failed(account.userMessage()) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { ProfileViewModel(appContainer().userRepository, appContainer().preferencesStore) }
        }
    }
}
