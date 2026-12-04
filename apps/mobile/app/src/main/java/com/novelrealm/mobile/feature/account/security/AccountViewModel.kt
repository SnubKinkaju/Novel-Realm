package com.novelrealm.mobile.feature.account.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.AuthProviderType
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.HttpURLConnection.HTTP_BAD_REQUEST
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.net.HttpURLConnection.HTTP_FORBIDDEN

internal const val WRONG_PASSWORD_MESSAGE = "Mot de passe actuel incorrect."
private const val GOOGLE_PASSWORD_MESSAGE =
    "Ce compte utilise la connexion Google : le mot de passe se gère chez Google."
private const val SHORT_PASSWORD_MESSAGE =
    "Le nouveau mot de passe doit faire au moins $PASSWORD_MIN_LENGTH caractères."

class AccountViewModel(
    private val userRepository: UserRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            val account = userRepository.getMe()

            if (account is ApiResult.Success) {
                val isGoogleAccount = account.data.provider == AuthProviderType.GOOGLE
                mutableUiState.update { it.copy(pseudo = account.data.pseudo, isGoogleAccount = isGoogleAccount) }
            }
        }
    }

    fun onAction(action: AccountAction) {
        when (action) {
            is AccountAction.EditPasswordForm -> mutableUiState.update { it.withPasswordForm(action.form) }
            AccountAction.ChangePassword -> changePassword()
            AccountAction.DeleteAccount -> deleteAccount()
            // The screen handles it.
            AccountAction.Back -> Unit
        }
    }

    private fun changePassword() {
        if (mutableUiState.value.isChangingPassword) return

        val form = mutableUiState.value.passwordForm
        mutableUiState.update { it.changingPassword() }
        viewModelScope.launch {
            val result = userRepository.changePassword(form.currentPassword, form.newPassword)
            mutableUiState.update { state ->
                when (result) {
                    is ApiResult.Success -> state.passwordChanged()
                    is ApiResult.Error -> state.passwordRefused(passwordMessage(result))
                }
            }
        }
    }

    private fun deleteAccount() {
        if (mutableUiState.value.isDeleting) return

        mutableUiState.update { it.copy(isDeleting = true, deleteError = null) }
        viewModelScope.launch {
            when (val result = userRepository.deleteAccount()) {
                is ApiResult.Success -> {
                    sessionStore.onLoggedOut()
                    mutableUiState.update { it.copy(isDeleting = false, accountDeleted = true) }
                }
                is ApiResult.Error -> mutableUiState.update {
                    it.copy(isDeleting = false, deleteError = result.userMessage())
                }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { AccountViewModel(appContainer().userRepository, appContainer().sessionStore) }
        }
    }
}

/** The API answers 403 to a wrong current password, so that it is never read as an expired session. */
private fun passwordMessage(error: ApiResult.Error): String = when (error.code) {
    HTTP_FORBIDDEN -> WRONG_PASSWORD_MESSAGE
    HTTP_CONFLICT -> error.message.ifBlank { GOOGLE_PASSWORD_MESSAGE }
    HTTP_BAD_REQUEST -> error.message.ifBlank { SHORT_PASSWORD_MESSAGE }
    else -> error.userMessage()
}
