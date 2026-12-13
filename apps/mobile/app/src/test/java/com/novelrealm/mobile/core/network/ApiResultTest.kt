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
    fun httpErrorsDecodeTheStableReasonAndNamedArgumentsIndependentlyOfTheMessage() = runTest {
        val body = """{"code":"SHELF_NAME_TAKEN","args":{"name":"Already read"},"extra":true}"""
        val result = safeApiCall { throw httpError(409, body) }

        assertEquals(ApiResult.Error(409, "Response.error()", reason = "SHELF_NAME_TAKEN",
            args = mapOf("name" to "Already read")), result)
    }

    @Test
    fun networkFailureHasNoStatus() = runTest {
        assertEquals(ApiResult.Error(null, "timeout"), safeApiCall { throw IOException("timeout") })
        assertEquals(ApiResult.Error(null, "Network unreachable"), safeApiCall { throw IOException() })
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
    fun cancellationIsNotTurnedIntoAnError() = runTest {
        val thrown = runCatching { safeApiCall { throw CancellationException("left the screen") } }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
    }

    private fun httpError(code: Int, body: String): HttpException =
        HttpException(Response.error<Unit>(code, body.toResponseBody("application/json".toMediaType())))
}
