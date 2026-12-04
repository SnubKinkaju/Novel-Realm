package com.novelrealm.mobile.data.remote.http

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

private const val UNREACHABLE_NETWORK = "Réseau injoignable"
private const val UNKNOWN_ERROR = "Erreur inconnue"
private const val UNREACHABLE_SERVER_MESSAGE = "Impossible de joindre le serveur. Vérifie ta connexion."
private const val EXPIRED_SESSION_MESSAGE = "Session expirée — reconnecte-toi."

/** `code` is the HTTP status of an error answer, and null when the call failed without one. */
sealed interface ApiResult<out T> {

    data class Success<T>(val data: T) : ApiResult<T>

    data class Error(val code: Int?, val message: String) : ApiResult<Nothing>
}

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
        ApiResult.Error(null, error.message ?: UNKNOWN_ERROR)
    } catch (error: KotlinNullPointerException) {
        ApiResult.Error(null, error.message ?: UNKNOWN_ERROR)
    }

fun ApiResult.Error.userMessage(): String = when (code) {
    null -> UNREACHABLE_SERVER_MESSAGE
    HTTP_UNAUTHORIZED -> EXPIRED_SESSION_MESSAGE
    else -> message.ifBlank { "Une erreur est survenue ($code)." }
}

/** The `message` of the server's error body, which says what went wrong better than the HTTP status line. */
private fun serverMessage(error: HttpException): String? =
    runCatching {
        error.response()?.errorBody()?.string()
            ?.takeIf { it.isNotBlank() }
            ?.let { body -> errorJson.decodeFromString<ApiErrorBody>(body).message }
    }.getOrNull()?.takeIf { it.isNotBlank() }
