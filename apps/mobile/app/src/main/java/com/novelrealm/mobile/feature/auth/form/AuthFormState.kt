package com.novelrealm.mobile.feature.auth.form

import com.novelrealm.mobile.R

interface AuthFormState {
    val isSubmitting: Boolean
    val error: com.novelrealm.mobile.core.designsystem.text.UiText?
    val errorField: AuthField?
    val showsExpiryNotice: Boolean get() = false
}

internal enum class AuthFormMode(val submitLabel: Int, val switchPrompt: Int, val switchAction: Int) {
    Login(R.string.auth_login_label, R.string.auth_register_prompt, R.string.auth_register_label),
    Register(R.string.auth_create_account_label, R.string.auth_login_prompt, R.string.auth_login_label),
}

/** A message of the whole form rather than of one of its fields. */
internal data class AuthNotice(val message: String, val error: Boolean)

internal data class AuthFormEvents(
    val onSubmit: (pseudo: String, email: String, password: String) -> Unit,
    val onEdit: (AuthField) -> Unit,
    val onSwitch: () -> Unit,
)

internal val AuthFormMode.passwordLabel: Int
    get() = if (this == AuthFormMode.Register) R.string.auth_password_minimum_label else AuthField.Password.label
