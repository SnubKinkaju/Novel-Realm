package com.novelrealm.mobile.feature.auth.form

import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.withoutStatus
import java.net.HttpURLConnection.HTTP_BAD_REQUEST
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

internal fun ApiResult.Error.authError(): AuthError = when (code) {
    null -> AuthError(withoutStatus("Impossible de joindre le serveur. Vérifiez votre connexion."))
    HTTP_UNAUTHORIZED -> AuthError("Adresse e-mail ou mot de passe incorrect.", AuthField.Password)
    HTTP_BAD_REQUEST -> invalidEmail()
    HTTP_CONFLICT -> if (message.startsWith("Ce pseudo", ignoreCase = true)) {
        AuthError(message, AuthField.Pseudo)
    } else {
        AuthError("Cette adresse e-mail est déjà utilisée.", AuthField.Email)
    }
    else -> AuthError("Le serveur n’a pas pu traiter votre demande. Réessayez.")
}
