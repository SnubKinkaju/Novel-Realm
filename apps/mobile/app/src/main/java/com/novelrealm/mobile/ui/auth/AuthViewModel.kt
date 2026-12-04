package com.novelrealm.mobile.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.local.SessionStore
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.repository.account.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val HTTP_BAD_REQUEST = 400
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_CONFLICT = 409

private const val UNREACHABLE_SERVER_MESSAGE = "Impossible de joindre le serveur. Vérifie ta connexion."
private const val WRONG_CREDENTIALS_MESSAGE = "Email ou mot de passe incorrect."
private const val EMAIL_TAKEN_MESSAGE = "Cet email est déjà utilisé."
private const val INVALID_INPUT_MESSAGE = "Informations invalides."

data class AuthFormState(
    val isSubmitting: Boolean = false,
    val error: String? = null,
)

/**
 * Signs the user in, up and out. Whether the user is signed in belongs to the [SessionStore], which the network layer
 * also updates when a token expires: the sign-in screens and the rest of the app observe the same state.
 */
class AuthViewModel(
    private val repository: AuthRepository,
    private val session: SessionStore,
) : ViewModel() {

    val isAuthenticated: StateFlow<Boolean> = session.isAuthenticated

    val sessionExpired: StateFlow<Boolean> = session.sessionExpired

    private val mutableForm = MutableStateFlow(AuthFormState())
    val form: StateFlow<AuthFormState> = mutableForm.asStateFlow()

    fun login(email: String, password: String) = submit { repository.login(email, password) }

    fun register(pseudo: String, email: String, password: String) =
        submit { repository.register(pseudo, email, password) }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            mutableForm.value = AuthFormState()
        }
    }

    fun clearError() {
        mutableForm.update { it.copy(error = null) }
    }

    fun acknowledgeExpiry() = session.acknowledgeExpiry()

    private fun submit(action: suspend () -> ApiResult<Unit>) {
        if (mutableForm.value.isSubmitting) return

        mutableForm.value = AuthFormState(isSubmitting = true)
        viewModelScope.launch {
            mutableForm.value = when (val result = action()) {
                is ApiResult.Success -> AuthFormState()
                is ApiResult.Error -> AuthFormState(error = userMessage(result))
            }
        }
    }

    private fun userMessage(error: ApiResult.Error): String = when (error.code) {
        null -> UNREACHABLE_SERVER_MESSAGE
        HTTP_UNAUTHORIZED -> error.message.ifBlank { WRONG_CREDENTIALS_MESSAGE }
        HTTP_CONFLICT -> error.message.ifBlank { EMAIL_TAKEN_MESSAGE }
        HTTP_BAD_REQUEST -> error.message.ifBlank { INVALID_INPUT_MESSAGE }
        else -> error.message.ifBlank { "Une erreur est survenue (${error.code})." }
    }
}
