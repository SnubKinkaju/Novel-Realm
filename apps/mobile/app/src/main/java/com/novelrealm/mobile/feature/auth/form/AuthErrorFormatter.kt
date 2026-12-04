package com.novelrealm.mobile.feature.auth.form

import com.novelrealm.mobile.core.network.ApiResult
import java.net.HttpURLConnection.HTTP_BAD_REQUEST
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

private const val UNREACHABLE_SERVER_MESSAGE = "Impossible de joindre le serveur. Vérifie ta connexion."
private const val WRONG_CREDENTIALS_MESSAGE = "Email ou mot de passe incorrect."
private const val EMAIL_TAKEN_MESSAGE = "Cet email est déjà utilisé."
private const val INVALID_INPUT_MESSAGE = "Informations invalides."

/** On the sign-in screens a 401 means wrong credentials, not an expired session as it does elsewhere. */
internal fun ApiResult.Error.authMessage(): String = when (code) {
    null -> UNREACHABLE_SERVER_MESSAGE
    HTTP_UNAUTHORIZED -> message.ifBlank { WRONG_CREDENTIALS_MESSAGE }
    HTTP_CONFLICT -> message.ifBlank { EMAIL_TAKEN_MESSAGE }
    HTTP_BAD_REQUEST -> message.ifBlank { INVALID_INPUT_MESSAGE }
    else -> message.ifBlank { "Une erreur est survenue ($code)." }
}
