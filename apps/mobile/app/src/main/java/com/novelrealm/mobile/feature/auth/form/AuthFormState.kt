package com.novelrealm.mobile.feature.auth.form

interface AuthFormState {
    val isSubmitting: Boolean
    val error: String?
    val errorField: AuthField?
    val showsExpiryNotice: Boolean get() = false
}

internal enum class AuthFormMode(val submitLabel: String, val switchPrompt: String, val switchAction: String) {
    Login("Se connecter", "Pas encore de compte ?", "S'inscrire"),
    Register("Créer mon compte", "Déjà un compte ?", "Se connecter"),
}

/** A message of the whole form rather than of one of its fields. */
internal data class AuthNotice(val message: String, val error: Boolean)

internal data class AuthFormEvents(
    val onSubmit: (pseudo: String, email: String, password: String) -> Unit,
    val onEdit: (AuthField) -> Unit,
    val onSwitch: () -> Unit,
)

internal val AuthFormMode.passwordLabel: String
    get() = if (this == AuthFormMode.Register) "Mot de passe (8 caractères min.)" else AuthField.Password.label
