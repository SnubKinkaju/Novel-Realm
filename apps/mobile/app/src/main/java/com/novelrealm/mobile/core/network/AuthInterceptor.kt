package com.novelrealm.mobile.data.remote.http

import com.novelrealm.mobile.data.local.TokenStorage
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

/**
 * Carries the session token on every authenticated call, ends the session when the server refuses it, and adopts the
 * token the server re-issues halfway through its life, so that an active reader is never sent back to the login.
 *
 * The public `/api/auth/` endpoints are left out: they need no token, and a 401 there means wrong credentials, not an
 * expired session.
 */
class AuthInterceptor(
    private val readToken: () -> String?,
    private val adoptToken: (String) -> Unit,
    private val onUnauthorized: () -> Unit,
) : Interceptor {

    constructor(tokenStorage: TokenStorage, onUnauthorized: () -> Unit) : this(
        readToken = tokenStorage::getToken,
        adoptToken = { token -> tokenStorage.saveSession(token, tokenStorage.getPseudo()) },
        onUnauthorized = onUnauthorized,
    )

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = readToken()?.takeIf { it.isNotBlank() }

        if (token == null || request.isAuthEndpoint()) return chain.proceed(request)

        val response = chain.proceed(request.withBearer(token))

        if (response.code == HTTP_UNAUTHORIZED) onUnauthorized()
        adoptRefreshedToken(response, token)

        return response
    }

    private fun adoptRefreshedToken(response: Response, currentToken: String) {
        val refreshed = response.header(REFRESHED_TOKEN_HEADER)

        if (!refreshed.isNullOrBlank() && refreshed != currentToken) adoptToken(refreshed)
    }

    private fun Request.isAuthEndpoint(): Boolean = url.encodedPath.contains(AUTH_PATH)

    private fun Request.withBearer(token: String): Request =
        newBuilder().header(AUTHORIZATION_HEADER, "$BEARER_PREFIX$token").build()

    companion object {
        /** Must stay equal to `AuthenticationService.REFRESHED_TOKEN_HEADER` in the API. */
        const val REFRESHED_TOKEN_HEADER = "X-Refreshed-Token"

        private const val AUTHORIZATION_HEADER = "Authorization"
        private const val BEARER_PREFIX = "Bearer "
        private const val AUTH_PATH = "/api/auth/"
    }
}
