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
import com.novelrealm.mobile.core.network.withoutStatus
import com.novelrealm.mobile.di.appContainer
import java.net.HttpURLConnection.HTTP_BAD_REQUEST
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal const val WRONG_PASSWORD_MESSAGE = "Mot de passe actuel incorrect."
private const val GOOGLE_PASSWORD_MESSAGE =
    "Ce compte utilise la connexion Google : le mot de passe se gère chez Google."
private const val SHORT_PASSWORD_MESSAGE =
    "Le nouveau mot de passe doit faire au moins $PASSWORD_MIN_LENGTH caractères."
private const val TOO_MANY_ATTEMPTS_MESSAGE = "Trop de tentatives. Réessayez dans quelques minutes."
private const val HTTP_TOO_MANY_REQUESTS = 429

class AccountViewModel(
    private val userRepository: UserRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = mutableUiState.asStateFlow()

    init {
        load()
    }

    private fun load() {
        mutableUiState.update { it.copy(loadError = null) }
        viewModelScope.launch {
            when (val result = userRepository.getMe()) {
                is ApiResult.Error -> mutableUiState.update { it.copy(loadError = result) }
                is ApiResult.Success -> mutableUiState.update {
                    it.copy(pseudo = result.data.pseudo, email = result.data.email,
                        isGoogleAccount = result.data.provider == AuthProviderType.GOOGLE)
                }
            }
        }
    }

    fun onAction(action: AccountAction) {
        when (action) {
            is AccountAction.EditPasswordForm -> mutableUiState.update { it.withPasswordForm(action.form) }
            AccountAction.ChangePassword -> changePassword()
            AccountAction.DeleteAccount -> deleteAccount()
            AccountAction.Refresh -> load()
            AccountAction.DismissSuccess -> mutableUiState.update { it.copy(passwordChanged = false) }
            AccountAction.DismissDeleteError -> mutableUiState.update { it.copy(deleteError = null) }
            AccountAction.Logout, AccountAction.EditProfile -> Unit
        }
    }

    private fun changePassword() {
        if (!mutableUiState.value.canChangePassword) return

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
            val account = sessionStore.account.value

            when (val result = userRepository.deleteAccount()) {
                is ApiResult.Success -> {
                    sessionStore.onAccountDeleted(account)
                    mutableUiState.update { it.copy(isDeleting = false, accountDeleted = true) }
                }
                is ApiResult.Error -> mutableUiState.update {
                    it.copy(isDeleting = false, deleteError = result.accountMessage())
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
    HTTP_TOO_MANY_REQUESTS -> error.message.ifBlank { TOO_MANY_ATTEMPTS_MESSAGE }
    else -> error.accountMessage()
}


internal fun ApiResult.Error.accountMessage(): String = when (code) {
    null -> withoutStatus("Impossible de joindre le serveur. Vérifiez votre connexion.")
    HTTP_UNAUTHORIZED -> "Votre session a expiré."
    else -> userMessage()
}
