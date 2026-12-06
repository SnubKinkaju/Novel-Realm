package com.novelrealm.mobile.feature.auth.register

import com.novelrealm.mobile.feature.auth.form.AuthError
import com.novelrealm.mobile.feature.auth.form.AuthField
import com.novelrealm.mobile.feature.auth.form.AuthFormState
import com.novelrealm.mobile.feature.auth.form.credentialError

data class RegisterUiState(
    override val isSubmitting: Boolean = false,
    override val error: String? = null,
    override val errorField: AuthField? = null,
) : AuthFormState {

    fun canSubmit(pseudo: String, email: String, password: String): Boolean =
        !isSubmitting && credentialError(email, password, pseudo) == null
}

internal fun RegisterUiState.failed(issue: AuthError): RegisterUiState =
    copy(isSubmitting = false, error = issue.message, errorField = issue.field)

internal fun RegisterUiState.clearError(submitting: Boolean = false): RegisterUiState =
    copy(isSubmitting = submitting, error = null, errorField = null)
