package com.novelrealm.mobile.ui.account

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
) {

    val canChangePassword: Boolean get() = passwordForm.isComplete && !isChangingPassword
}
