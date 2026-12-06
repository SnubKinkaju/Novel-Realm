package com.novelrealm.mobile.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR
import java.net.HttpURLConnection.HTTP_VERSION
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

private const val UNREACHABLE_NETWORK = "Réseau injoignable"
private const val UNKNOWN_ERROR = "Erreur inconnue"
private const val UNREACHABLE_SERVER_MESSAGE = "Impossible de joindre le serveur. Vérifiez votre connexion."
private const val EXPIRED_SESSION_MESSAGE = "Session expirée — reconnectez-vous."
private const val UNEXPECTED_ANSWER_MESSAGE = "Réponse inattendue du serveur. Mettez à jour l’application."

/** How a call failed: the server answered with an error status, no answer arrived, or the answer did not decode. */
enum class ApiErrorKind { Http, Connection, Decode }

/** `code` is the HTTP status of an error answer, and null when the call failed without one. */
sealed interface ApiResult<out T> {

    data class Success<T>(val data: T) : ApiResult<T>

    data class Error(
        val code: Int?,
        val message: String,
        val kind: ApiErrorKind = if (code == null) ApiErrorKind.Connection else ApiErrorKind.Http,
    ) : ApiResult<Nothing>
}

/** The server was not reached, so data kept on the device may stand in for its answer. */
val ApiResult.Error.isConnectionFailure: Boolean get() = kind == ApiErrorKind.Connection

fun <T> ApiResult<T>.dataOrNull(): T? = (this as? ApiResult.Success)?.data

@Serializable
private data class ApiErrorBody(val message: String? = null)

private val errorJson = Json { ignoreUnknownKeys = true }

/**
 * Runs a Retrofit call and turns the ways it fails into an [ApiResult.Error]: the server answered with an error status
 * ([HttpException]), the network failed ([IOException]), the body did not match its DTO (a `SerializationException`,
 * which is an [IllegalArgumentException]), or the server sent no body for a non-null type
 * ([KotlinNullPointerException]).
 */
suspend fun <T> safeApiCall(block: suspend () -> T): ApiResult<T> =
    try {
        ApiResult.Success(block())
    } catch (error: HttpException) {
        ApiResult.Error(error.code(), serverMessage(error) ?: error.message())
    } catch (error: IOException) {
        ApiResult.Error(null, error.message ?: UNREACHABLE_NETWORK)
    } catch (error: IllegalArgumentException) {
        ApiResult.Error(null, error.message ?: UNKNOWN_ERROR, ApiErrorKind.Decode)
    } catch (error: KotlinNullPointerException) {
        ApiResult.Error(null, error.message ?: UNKNOWN_ERROR, ApiErrorKind.Decode)
    }

/**
 * The words of a failure without an HTTP status: [unreached] when no answer arrived, and [undecoded] when the answer
 * did not decode, which no connection would fix.
 */
fun ApiResult.Error.withoutStatus(unreached: String, undecoded: String = UNEXPECTED_ANSWER_MESSAGE): String =
    if (kind == ApiErrorKind.Decode) undecoded else unreached

fun ApiResult.Error.userMessage(): String = when {
    kind == ApiErrorKind.Decode -> UNEXPECTED_ANSWER_MESSAGE
    code == null -> UNREACHABLE_SERVER_MESSAGE
    code == HTTP_UNAUTHORIZED -> EXPIRED_SESSION_MESSAGE
    else -> message.ifBlank { "Une erreur est survenue ($code)." }
}

internal enum class HttpMessagePolicy { ServerMessage, Sanitized, ServerUnavailable }

internal fun ApiResult.Error.presentationMessage(policy: HttpMessagePolicy): String = when {
    kind == ApiErrorKind.Decode -> "Réponse inattendue du serveur. Mettez à jour l’application."
    code == null -> "Impossible de joindre le serveur. Vérifiez votre connexion."
    code == HTTP_UNAUTHORIZED -> "Votre session a expiré. Reconnectez-vous."
    else -> when {
        policy == HttpMessagePolicy.Sanitized -> "Le serveur n’a pas pu traiter votre demande."
        policy == HttpMessagePolicy.ServerUnavailable && code in HTTP_INTERNAL_ERROR..HTTP_VERSION ->
            "Le serveur est indisponible pour le moment. Réessayez."
        else -> userMessage()
    }
}

/** The `message` of the server's error body, which says what went wrong better than the HTTP status line. */
private fun serverMessage(error: HttpException): String? =
    runCatching {
        error.response()?.errorBody()?.string()
            ?.takeIf { it.isNotBlank() }
            ?.let { body -> errorJson.decodeFromString<ApiErrorBody>(body).message }
    }.getOrNull()?.takeIf { it.isNotBlank() }
