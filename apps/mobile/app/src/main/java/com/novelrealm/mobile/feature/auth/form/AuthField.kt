package com.novelrealm.mobile.feature.auth.form

enum class AuthField(val label: String) {
    Pseudo("Pseudo (3 à 30 caractères)"), Email("Email"), Password("Mot de passe"),
}

internal data class AuthError(val message: String, val field: AuthField? = null)

private val PSEUDO_LENGTH = 3..30
private const val MINIMUM_PASSWORD_LENGTH = 8

// The API refuses a new password over the 72 bytes bcrypt hashes; the sign-in itself keeps no limit.
private const val MAXIMUM_PASSWORD_BYTES = 72

internal fun credentialError(email: String, password: String, pseudo: String? = null): AuthError? = when {
    pseudo != null && pseudo.trim().length !in PSEUDO_LENGTH ->
        AuthError("Choisissez un pseudo de 3 à 30 caractères.", AuthField.Pseudo)
    email.isBlank() -> AuthError("Saisissez votre adresse e-mail.", AuthField.Email)
    !plausibleEmail(email.trim()) -> invalidEmail()
    password.isBlank() -> AuthError("Saisissez votre mot de passe.", AuthField.Password)
    pseudo != null && password.length < MINIMUM_PASSWORD_LENGTH ->
        AuthError("Utilisez au moins 8 caractères.", AuthField.Password)
    pseudo != null && password.encodeToByteArray().size > MAXIMUM_PASSWORD_BYTES ->
        AuthError("Mot de passe trop long : 72 caractères au plus, moins avec des accents.", AuthField.Password)
    else -> null
}

// The server validates quoted local parts and international domains.
private fun plausibleEmail(email: String): Boolean {
    val separator = email.lastIndexOf('@')

    return separator > 0 && separator < email.lastIndex && email.substring(separator + 1).none(Char::isWhitespace)
}

internal fun invalidEmail() = AuthError("Saisissez une adresse e-mail valide.", AuthField.Email)
