package com.novelrealm.mobile.feature.auth.register

import com.novelrealm.mobile.feature.auth.form.AuthError
import com.novelrealm.mobile.feature.auth.form.AuthField
import com.novelrealm.mobile.feature.auth.form.AuthFormState
import com.novelrealm.mobile.feature.auth.form.credentialError
import com.novelrealm.mobile.core.designsystem.text.UiText

data class RegisterUiState(
    override val isSubmitting: Boolean = false,
    override val error: UiText? = null,
    override val errorField: AuthField? = null,
    override val fieldErrors: Map<AuthField, UiText> = emptyMap(),
) : AuthFormState {

    fun canSubmit(pseudo: String, email: String, password: String): Boolean =
        !isSubmitting && credentialError(email, password, pseudo) == null
}

internal fun RegisterUiState.failed(issue: AuthError): RegisterUiState =
    copy(isSubmitting = false, error = issue.message, errorField = issue.field, fieldErrors = issue.fieldErrors)

internal fun RegisterUiState.clearError(submitting: Boolean = false): RegisterUiState =
    copy(isSubmitting = submitting, error = null, errorField = null, fieldErrors = emptyMap())
