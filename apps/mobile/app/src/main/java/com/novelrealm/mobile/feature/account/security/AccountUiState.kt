package com.novelrealm.mobile.feature.account.security

import com.novelrealm.mobile.core.network.ApiResult

internal const val PASSWORD_MIN_LENGTH = 8

data class PasswordForm(
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmation: String = "",
) {

    val isNewPasswordTooShort: Boolean get() = newPassword.isNotEmpty() && newPassword.length < PASSWORD_MIN_LENGTH

    val isConfirmationMismatched: Boolean get() = confirmation.isNotEmpty() && confirmation != newPassword

    val isComplete: Boolean
        get() = currentPassword.isNotBlank() && newPassword.length >= PASSWORD_MIN_LENGTH && confirmation == newPassword
}

/** [pseudo] is what the user types again to confirm the deletion of the account. */
data class AccountUiState(
    val pseudo: String = "",
    val isGoogleAccount: Boolean = false,
    val passwordForm: PasswordForm = PasswordForm(),
    val isChangingPassword: Boolean = false,
    val passwordError: String? = null,
    val passwordChanged: Boolean = false,
    val isDeleting: Boolean = false,
    val deleteError: String? = null,
    val accountDeleted: Boolean = false,
    val email: String? = null,
    val loadError: ApiResult.Error? = null,
) {

    val canChangePassword: Boolean get() = passwordForm.isComplete && !isChangingPassword
}

internal fun AccountUiState.withPasswordForm(form: PasswordForm): AccountUiState =
    copy(passwordForm = form, passwordError = null, passwordChanged = false)

internal fun AccountUiState.changingPassword(): AccountUiState =
    copy(isChangingPassword = true, passwordError = null, passwordChanged = false)

internal fun AccountUiState.passwordChanged(): AccountUiState =
    copy(isChangingPassword = false, passwordChanged = true, passwordForm = PasswordForm())

internal fun AccountUiState.passwordRefused(message: String): AccountUiState =
    copy(isChangingPassword = false, passwordError = message)
