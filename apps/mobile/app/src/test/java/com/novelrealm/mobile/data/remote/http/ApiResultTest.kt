package com.novelrealm.mobile.data.remote.http

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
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
    fun undecodableBodyHasNoStatus() = runTest {
        val result = safeApiCall { throw SerializationException("Unexpected JSON token") }

        assertEquals(ApiResult.Error(null, "Unexpected JSON token"), result)
    }

    @Test
    fun cancellationIsNotTurnedIntoAnError() = runTest {
        val thrown = runCatching { safeApiCall { throw CancellationException("left the screen") } }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
    }

    @Test
    fun userMessageExplainsTheFailureToTheReader() {
        assertEquals(
            "Impossible de joindre le serveur. Vérifie ta connexion.",
            ApiResult.Error(null, "timeout").userMessage(),
        )

        assertEquals("Session expirée — reconnecte-toi.", ApiResult.Error(UNAUTHORIZED, SERVER_MESSAGE).userMessage())
        assertEquals(SERVER_MESSAGE, ApiResult.Error(NOT_FOUND, SERVER_MESSAGE).userMessage())
        assertEquals("Une erreur est survenue (500).", ApiResult.Error(SERVER_ERROR, " ").userMessage())
    }

    private fun httpError(code: Int, body: String): HttpException =
        HttpException(Response.error<Unit>(code, body.toResponseBody("application/json".toMediaType())))
}
