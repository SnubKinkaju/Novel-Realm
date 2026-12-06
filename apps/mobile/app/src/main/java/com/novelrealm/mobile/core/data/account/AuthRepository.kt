package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.api.AuthApi
import com.novelrealm.client.model.LoginRequest
import com.novelrealm.client.model.RegisterRequest
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/**
 * Signs the user in and out. The session lives in the shared [SessionStore], so that an expiry the network layer
 * detects and a sign-in or sign-out the user asks for change the same observable state.
 *
 * [unregisterDevice] runs first on a sign-out, while the token still authenticates the calls: the server then stops
 * sending the push notifications of the account to this phone.
 */
class AuthRepository(
    private val authApi: AuthApi,
    private val session: SessionStore,
    private val preferences: PreferencesStore? = null,
    private val unregisterDevice: suspend () -> Unit = {},
) {

    suspend fun login(email: String, password: String): ApiResult<Unit> {
        val request = LoginRequest(email = email.trim(), password = password)

        return when (val result = safeApiCall { authApi.login(request) }) {
            is ApiResult.Success -> {
                preferences?.hydrateAccount(result.data.id, result.data.preferences)
                session.onAuthenticated(result.data.token, result.data.pseudo, result.data.id)
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
        }
    }

    /** Registration returns no token, so a login with the same credentials follows it to open the session. */
    suspend fun register(pseudo: String, email: String, password: String): ApiResult<Unit> {
        val request = RegisterRequest(pseudo = pseudo.trim(), email = email.trim(), password = password)

        return when (val registration = safeApiCall { authApi.register(request) }) {
            is ApiResult.Error -> registration
            is ApiResult.Success -> login(email, password)
        }
    }

    /** Tells the server on a best-effort basis: the local session closes even offline, whatever the call returns. */
    suspend fun logout() {
        unregisterDevice()
        safeApiCall { authApi.logout() }
        session.onLoggedOut()
    }
}
