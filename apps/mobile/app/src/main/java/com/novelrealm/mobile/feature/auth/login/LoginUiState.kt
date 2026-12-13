package com.novelrealm.mobile.feature.auth.login

import com.novelrealm.mobile.feature.auth.form.AuthError
import com.novelrealm.mobile.feature.auth.form.AuthField
import com.novelrealm.mobile.feature.auth.form.AuthFormState
import com.novelrealm.mobile.feature.auth.form.credentialError
import com.novelrealm.mobile.core.designsystem.text.UiText

/** [sessionExpired] is true when the last session ended on a 401, so that the screen can say why. */
data class LoginUiState(
    override val isSubmitting: Boolean = false,
    override val error: UiText? = null,
    val sessionExpired: Boolean = false,
    override val errorField: AuthField? = null,
    override val fieldErrors: Map<AuthField, UiText> = emptyMap(),
) : AuthFormState {

    override val showsExpiryNotice: Boolean get() = sessionExpired && error == null

    fun canSubmit(email: String, password: String): Boolean =
        !isSubmitting && credentialError(email, password) == null
}

internal fun LoginUiState.failed(issue: AuthError): LoginUiState =
    copy(isSubmitting = false, error = issue.message, errorField = issue.field, fieldErrors = issue.fieldErrors)

internal fun LoginUiState.clearError(submitting: Boolean = false): LoginUiState =
    copy(isSubmitting = submitting, error = null, errorField = null, fieldErrors = emptyMap())
