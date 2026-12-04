package com.novelrealm.mobile.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.local.SessionStore
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.account.UserRepository
import java.net.HttpURLConnection.HTTP_BAD_REQUEST
import java.net.HttpURLConnection.HTTP_CONFLICT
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

class AccountViewModel(
    private val userRepository: UserRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {

    private val mutableState = MutableStateFlow(AccountUiState())
    val state: StateFlow<AccountUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val account = userRepository.getMe()
            if (account is ApiResult.Success) {
                mutableState.update {
                    it.copy(pseudo = account.data.pseudo, isGoogleAccount = account.data.isGoogleAccount)
                }
            }
        }
    }

    fun editPasswordForm(form: PasswordForm) {
        mutableState.update { it.copy(passwordForm = form, passwordError = null, passwordChanged = false) }
    }

    fun changePassword() {
        if (mutableState.value.isChangingPassword) return

        val form = mutableState.value.passwordForm
        mutableState.update { it.copy(isChangingPassword = true, passwordError = null, passwordChanged = false) }
        viewModelScope.launch {
            when (val result = userRepository.changePassword(form.currentPassword, form.newPassword)) {
                is ApiResult.Success -> mutableState.update {
                    it.copy(isChangingPassword = false, passwordChanged = true, passwordForm = PasswordForm())
                }
                is ApiResult.Error -> mutableState.update {
                    it.copy(isChangingPassword = false, passwordError = passwordMessage(result))
                }
            }
        }
    }

    fun deleteAccount() {
        if (mutableState.value.isDeleting) return

        mutableState.update { it.copy(isDeleting = true, deleteError = null) }
        viewModelScope.launch {
            when (val result = userRepository.deleteAccount()) {
                is ApiResult.Success -> {
                    sessionStore.onLoggedOut()
                    mutableState.update { it.copy(isDeleting = false, accountDeleted = true) }
                }
                is ApiResult.Error -> mutableState.update {
                    it.copy(isDeleting = false, deleteError = result.userMessage())
                }
            }
        }
    }
}

/** Here a 401 does not mean an expired session, as it does elsewhere, but a wrong current password. */
private fun passwordMessage(error: ApiResult.Error): String = when (error.code) {
    HTTP_UNAUTHORIZED -> WRONG_PASSWORD_MESSAGE
    HTTP_CONFLICT -> error.message.ifBlank { GOOGLE_PASSWORD_MESSAGE }
    HTTP_BAD_REQUEST -> error.message.ifBlank { SHORT_PASSWORD_MESSAGE }
    else -> error.userMessage()
}
