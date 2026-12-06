package com.novelrealm.mobile.feature.auth.form

interface AuthFormState {
    val isSubmitting: Boolean
    val error: String?
    val errorField: AuthField?
    val showsExpiryNotice: Boolean get() = false
}

internal enum class AuthFormMode(val subtitle: String, val submitLabel: String, val switchLabel: String) {
    Login("Ravi de vous revoir 📚", "Se connecter", "Pas encore de compte ? S'inscrire"),
    Register("Créez votre compte ✨", "Créer mon compte", "Déjà un compte ? Se connecter"),
}

internal data class AuthFormEvents(
    val onSubmit: (pseudo: String, email: String, password: String) -> Unit,
    val onEdit: (AuthField) -> Unit,
    val onSwitch: () -> Unit,
)

internal val AuthFormMode.passwordLabel: String
    get() = if (this == AuthFormMode.Register) "Mot de passe (8 caractères min.)" else AuthField.Password.label
