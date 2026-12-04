package com.novelrealm.mobile.feature.auth.register

// The bounds of the server's validation, checked here only to spare a round trip: the server stays the judge.
private val PSEUDO_LENGTH = 3..30
private const val MINIMUM_PASSWORD_LENGTH = 8

data class RegisterUiState(
    val isSubmitting: Boolean = false,
    val error: String? = null,
) {

    fun canSubmit(pseudo: String, email: String, password: String): Boolean =
        pseudo.trim().length in PSEUDO_LENGTH &&
            email.isNotBlank() &&
            password.length >= MINIMUM_PASSWORD_LENGTH &&
            !isSubmitting
}

internal fun RegisterUiState.submitting(): RegisterUiState = copy(isSubmitting = true, error = null)

internal fun RegisterUiState.failed(message: String): RegisterUiState = copy(isSubmitting = false, error = message)

internal fun RegisterUiState.succeeded(): RegisterUiState = copy(isSubmitting = false, error = null)
