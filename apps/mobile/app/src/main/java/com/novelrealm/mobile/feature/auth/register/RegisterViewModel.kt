package com.novelrealm.mobile.feature.auth.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.account.AuthRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.auth.form.authMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Creates the account, then signs in with the same credentials: the root of the app leaves the sign-in on its own. */
class RegisterViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val mutableUiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = mutableUiState.asStateFlow()

    fun onAction(action: RegisterAction) {
        when (action) {
            is RegisterAction.Submit -> submit(action)
            RegisterAction.OpenLogin -> mutableUiState.update { it.copy(error = null) }
        }
    }

    private fun submit(form: RegisterAction.Submit) {
        if (mutableUiState.value.isSubmitting) return

        mutableUiState.update { it.submitting() }
        viewModelScope.launch {
            val result = authRepository.register(form.pseudo, form.email, form.password)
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
            initializer { RegisterViewModel(appContainer().authRepository) }
        }
    }
}
