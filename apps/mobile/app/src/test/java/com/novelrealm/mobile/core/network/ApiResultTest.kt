package com.novelrealm.mobile.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

private const val NOT_FOUND = 404
private const val UNAUTHORIZED = 401
private const val SERVER_ERROR = 500
private const val SERVER_MESSAGE = "Email ou mot de passe incorrect"

class ApiResultTest {

    @Test
    fun successCarriesTheValueOfTheCall() = runTest {
        assertEquals(ApiResult.Success(SERVER_MESSAGE), safeApiCall { SERVER_MESSAGE })
    }

    @Test
    fun httpErrorCarriesTheStatusAndTheMessageOfTheServer() = runTest {
        val result = safeApiCall { throw httpError(NOT_FOUND, """{"message":"$SERVER_MESSAGE","status":404}""") }

        assertEquals(ApiResult.Error(NOT_FOUND, SERVER_MESSAGE), result)
    }

    @Test
    fun httpErrorWithoutMessageFallsBackToTheStatusLine() = runTest {
        val result = safeApiCall { throw httpError(NOT_FOUND, "") }

        assertEquals(ApiResult.Error(NOT_FOUND, "Response.error()"), result)
    }

    @Test
    fun networkFailureHasNoStatus() = runTest {
        assertEquals(ApiResult.Error(null, "timeout"), safeApiCall { throw IOException("timeout") })
        assertEquals(ApiResult.Error(null, "Réseau injoignable"), safeApiCall { throw IOException() })
    }

    @Test
    fun undecodableBodyHasNoStatusAndIsNotAConnectionFailure() = runTest {
        val result = safeApiCall { throw SerializationException("Unexpected JSON token") }

        assertEquals(ApiResult.Error(null, "Unexpected JSON token", ApiErrorKind.Decode), result)
        assertFalse((result as ApiResult.Error).isConnectionFailure)
    }

    @Test
    fun everyWriteFollowsOneRetryPolicy() {
        val fates = mapOf(
            ApiResult.Success(Unit) to WriteFate.Delivered,
            ApiResult.Error(null, "Unexpected JSON token", ApiErrorKind.Decode) to WriteFate.Delivered,
            ApiResult.Error(null, "timeout") to WriteFate.Later,
            ApiResult.Error(UNAUTHORIZED, "") to WriteFate.Later,
            ApiResult.Error(408, "") to WriteFate.Later,
            ApiResult.Error(429, "") to WriteFate.Later,
            ApiResult.Error(SERVER_ERROR, "") to WriteFate.Later,
            ApiResult.Error(503, "") to WriteFate.Later,
            ApiResult.Error(400, "") to WriteFate.Refused,
            ApiResult.Error(403, "") to WriteFate.Refused,
            ApiResult.Error(NOT_FOUND, "") to WriteFate.Refused,
            ApiResult.Error(409, "") to WriteFate.Refused,
        )

        assertEquals(fates, fates.mapValues { (result, _) -> result.writeFate })
        assertTrue(ApiResult.Error(503, "").isTransient)
        assertFalse(ApiResult.Error(NOT_FOUND, "").isTransient)
    }

    @Test
    fun onlyAFailureWithoutAnswerIsAConnectionFailure() {
        assertTrue(ApiResult.Error(null, "timeout").isConnectionFailure)
        assertFalse(ApiResult.Error(SERVER_ERROR, SERVER_MESSAGE).isConnectionFailure)
    }

    @Test
    fun undecodableAnswerAsksForAnUpdateRatherThanTheConnection() {
        val failure = ApiResult.Error(null, "Unexpected JSON token", ApiErrorKind.Decode)

        assertEquals("Réponse inattendue du serveur. Mettez à jour l’application.", failure.userMessage())
        assertEquals("Réponse inattendue du serveur. Mettez à jour l’application.",
            failure.presentationMessage(HttpMessagePolicy.ServerMessage))
    }

    @Test
    fun aFailureWithoutStatusBlamesTheConnectionOnlyWhenNoAnswerArrived() {
        val unreached = ApiResult.Error(null, "timeout")
        val undecoded = ApiResult.Error(null, "Unexpected JSON token", ApiErrorKind.Decode)

        assertEquals("Hors connexion", unreached.withoutStatus("Hors connexion"))
        assertEquals("Réponse inattendue du serveur. Mettez à jour l’application.",
            undecoded.withoutStatus("Hors connexion"))
        assertEquals("Chargement impossible", undecoded.withoutStatus("Hors connexion", "Chargement impossible"))
    }

    @Test
    fun cancellationIsNotTurnedIntoAnError() = runTest {
        val thrown = runCatching { safeApiCall { throw CancellationException("left the screen") } }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
    }

    @Test
    fun userMessageExplainsTheFailureToTheReader() {
        assertEquals(
            "Impossible de joindre le serveur. Vérifiez votre connexion.",
            ApiResult.Error(null, "timeout").userMessage(),
        )

        assertEquals("Session expirée — reconnectez-vous.", ApiResult.Error(UNAUTHORIZED, SERVER_MESSAGE).userMessage())
        assertEquals(SERVER_MESSAGE, ApiResult.Error(NOT_FOUND, SERVER_MESSAGE).userMessage())
        assertEquals("Une erreur est survenue (500).", ApiResult.Error(SERVER_ERROR, " ").userMessage())
    }

    @Test
    fun eachPresentationPolicyKeepsItsHttpFallback() {
        val offline = "Impossible de joindre le serveur. Vérifiez votre connexion."
        val expired = "Votre session a expiré. Reconnectez-vous."
        val generic = "Le serveur n’a pas pu traiter votre demande."
        val unavailable = "Le serveur est indisponible pour le moment. Réessayez."
        val failures = listOf(null, UNAUTHORIZED, NOT_FOUND, SERVER_ERROR).map { ApiResult.Error(it, SERVER_MESSAGE) }

        assertEquals(listOf(offline, expired, generic, generic),
            failures.map { it.presentationMessage(HttpMessagePolicy.Sanitized) })
        assertEquals(listOf(offline, expired, SERVER_MESSAGE, unavailable),
            failures.map { it.presentationMessage(HttpMessagePolicy.ServerUnavailable) })
        assertEquals(listOf(offline, expired, SERVER_MESSAGE, SERVER_MESSAGE),
            failures.map { it.presentationMessage(HttpMessagePolicy.ServerMessage) })
    }

    private fun httpError(code: Int, body: String): HttpException =
        HttpException(Response.error<Unit>(code, body.toResponseBody("application/json".toMediaType())))
}
