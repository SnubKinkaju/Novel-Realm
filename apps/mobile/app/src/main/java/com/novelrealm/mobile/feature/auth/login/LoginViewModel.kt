package com.novelrealm.mobile.feature.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.account.AuthRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.auth.form.authMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Signs the user in. Whether the user is signed in belongs to the [SessionStore], which the network layer also updates
 * when a token expires: the root of the app observes it and leaves the sign-in screens on its own.
 */
class LoginViewModel(
    private val authRepository: AuthRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(LoginUiState(sessionExpired = sessionStore.sessionExpired.value))
    val uiState: StateFlow<LoginUiState> = mutableUiState.asStateFlow()

    init {
        sessionStore.sessionExpired
            .onEach { expired -> mutableUiState.update { it.copy(sessionExpired = expired) } }
            .launchIn(viewModelScope)
    }

    fun onAction(action: LoginAction) {
        when (action) {
            is LoginAction.Submit -> submit(action.email, action.password)
            LoginAction.OpenRegister -> {
                sessionStore.acknowledgeExpiry()
                mutableUiState.update { it.copy(error = null) }
            }
        }
    }

    private fun submit(email: String, password: String) {
        if (mutableUiState.value.isSubmitting) return

        sessionStore.acknowledgeExpiry()
        mutableUiState.update { it.submitting() }
        viewModelScope.launch {
            val result = authRepository.login(email, password)
            mutableUiState.update { state ->
                when (result) {
                    is ApiResult.Success -> state.succeeded()
                    is ApiResult.Error -> state.failed(result.authMessage())
                }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { LoginViewModel(appContainer().authRepository, appContainer().sessionStore) }
        }
    }
}
