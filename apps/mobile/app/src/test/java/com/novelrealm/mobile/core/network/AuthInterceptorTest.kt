package com.novelrealm.mobile.core.network

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val TOKEN = "current-token"
private const val REISSUED_TOKEN = "reissued-token"
private const val NOVELS_URL = "http://localhost/api/novels"
private const val LOGIN_URL = "http://localhost/api/auth/login"
private const val OK = 200
private const val UNAUTHORIZED = 401

class AuthInterceptorTest {

    private val session = SessionStub()

    @Test
    fun authenticatedCallCarriesTheBearerToken() {
        session.token = TOKEN

        val server = ServerStub()

        call(NOVELS_URL, server)

        assertEquals("Bearer $TOKEN", server.received?.header("Authorization"))
    }

    @Test
    fun callWithoutTokenGoesOutUnchanged() {
        val server = ServerStub()

        call(NOVELS_URL, server)

        assertNull(server.received?.header("Authorization"))
    }

    @Test
    fun authEndpointNeverCarriesTheToken() {
        session.token = TOKEN

        val server = ServerStub()

        call(LOGIN_URL, server)

        assertNull(server.received?.header("Authorization"))
    }

    @Test
    fun refusedTokenEndsTheSession() {
        session.token = TOKEN

        call(NOVELS_URL, ServerStub(code = UNAUTHORIZED))

        assertEquals(1, session.unauthorizedCount)
    }

    @Test
    fun refusedTokenReplacedDuringTheCallLeavesTheNewSessionAlone() {
        session.token = TOKEN

        call(NOVELS_URL, ServerStub(code = UNAUTHORIZED, onReceive = { session.token = REISSUED_TOKEN }))

        assertEquals(0, session.unauthorizedCount)
    }

    @Test
    fun refusedLoginLeavesTheSessionAlone() {
        session.token = TOKEN

        call(LOGIN_URL, ServerStub(code = UNAUTHORIZED))

        assertEquals(0, session.unauthorizedCount)
    }

    @Test
    fun reissuedTokenReplacesTheCurrentOne() {
        session.token = TOKEN

        call(NOVELS_URL, ServerStub(refreshedToken = REISSUED_TOKEN))

        assertEquals(listOf(REISSUED_TOKEN), session.adoptedTokens)
    }

    @Test
    fun reissuedTokenIsIgnoredWhenUnchangedOrAnonymous() {
        session.token = TOKEN
        call(NOVELS_URL, ServerStub(refreshedToken = TOKEN))

        session.token = null
        call(NOVELS_URL, ServerStub(refreshedToken = REISSUED_TOKEN))

        assertEquals(emptyList<String>(), session.adoptedTokens)
    }

    private fun call(url: String, server: ServerStub) {
        val interceptor = AuthInterceptor(
            readToken = { session.token },
            adoptToken = { session.adoptedTokens = session.adoptedTokens + it },
            onUnauthorized = { session.unauthorizedCount += 1 },
        )

        val client = OkHttpClient.Builder().addInterceptor(interceptor).addInterceptor(server).build()
        client.newCall(Request.Builder().url(url).build()).execute().close()
    }
}

private class SessionStub {
    var token: String? = null
    var adoptedTokens: List<String> = emptyList()
    var unauthorizedCount = 0
}

/** Answers in place of the network, and keeps the request as it left the interceptors. */
private class ServerStub(
    private val code: Int = OK,
    private val refreshedToken: String? = null,
    private val onReceive: () -> Unit = {},
) : Interceptor {

    var received: Request? = null
        private set

    override fun intercept(chain: Interceptor.Chain): Response {
        received = chain.request()
        onReceive()

        val response = Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("stub")
            .body("".toResponseBody())
        refreshedToken?.let { response.header(AuthInterceptor.REFRESHED_TOKEN_HEADER, it) }

        return response.build()
    }
}
