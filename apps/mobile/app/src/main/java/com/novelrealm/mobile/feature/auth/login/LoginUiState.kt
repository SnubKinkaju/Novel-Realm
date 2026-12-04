package com.novelrealm.mobile.feature.auth.login

/** [sessionExpired] is true when the last session ended on a 401, so that the screen can say why. */
data class LoginUiState(
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val sessionExpired: Boolean = false,
) {

    val showsExpiryNotice: Boolean get() = sessionExpired && error == null

    fun canSubmit(email: String, password: String): Boolean =
        email.isNotBlank() && password.isNotBlank() && !isSubmitting
}

internal fun LoginUiState.submitting(): LoginUiState = copy(isSubmitting = true, error = null)

internal fun LoginUiState.failed(message: String): LoginUiState = copy(isSubmitting = false, error = message)

internal fun LoginUiState.succeeded(): LoginUiState = copy(isSubmitting = false, error = null)
