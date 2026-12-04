package com.novelrealm.mobile.data.repository.account

import com.novelrealm.mobile.data.local.SessionStore
import com.novelrealm.mobile.data.remote.api.account.AuthApi
import com.novelrealm.mobile.data.remote.dto.account.LoginRequestDto
import com.novelrealm.mobile.data.remote.dto.account.RegisterRequestDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

/**
 * Signs the user in and out. The session lives in the shared [SessionStore], so that an expiry the network layer
 * detects and a sign-in or sign-out the user asks for change the same observable state.
 */
class AuthRepository(
    private val authApi: AuthApi,
    private val session: SessionStore,
) {

    suspend fun login(email: String, password: String): ApiResult<Unit> {
        val request = LoginRequestDto(email = email.trim(), password = password)

        return when (val result = safeApiCall { authApi.login(request) }) {
            is ApiResult.Success -> {
                session.onAuthenticated(result.data.token, result.data.pseudo)
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
        }
    }

    /** Registration returns no token, so a login with the same credentials follows it to open the session. */
    suspend fun register(pseudo: String, email: String, password: String): ApiResult<Unit> {
        val request = RegisterRequestDto(pseudo = pseudo.trim(), email = email.trim(), password = password)

        return when (val registration = safeApiCall { authApi.register(request) }) {
            is ApiResult.Error -> registration
            is ApiResult.Success -> login(email, password)
        }
    }

    /** Tells the server on a best-effort basis: the local session closes even offline, whatever the call returns. */
    suspend fun logout() {
        safeApiCall { authApi.logout() }
        session.onLoggedOut()
    }
}
