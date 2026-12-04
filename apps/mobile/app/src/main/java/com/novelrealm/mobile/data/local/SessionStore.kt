package com.novelrealm.mobile.data.local

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The single source of truth of the session, shared by the sign-in screens and the network layer.
 *
 * The session can end away from the sign-in screens: any call answered with a 401, once the token expired, makes the
 * network layer call [onUnauthorized]. The entry point of the app observes [isAuthenticated] and brings the user back
 * to the sign-in screen, wherever they were.
 */
class SessionStore(
    private val tokenStorage: TokenStorage,
    private val onSessionEnded: () -> Unit = {},
) {

    private val mutableIsAuthenticated = MutableStateFlow(tokenStorage.hasToken())
    val isAuthenticated: StateFlow<Boolean> = mutableIsAuthenticated.asStateFlow()

    private val mutablePseudo = MutableStateFlow(tokenStorage.getPseudo())
    val pseudo: StateFlow<String?> = mutablePseudo.asStateFlow()

    private val mutableSessionExpired = MutableStateFlow(false)

    /** True only when the session ended on a 401, so that the sign-in screen can say why. */
    val sessionExpired: StateFlow<Boolean> = mutableSessionExpired.asStateFlow()

    fun onAuthenticated(token: String, pseudo: String?) {
        tokenStorage.saveSession(token, pseudo)
        mutablePseudo.value = pseudo
        mutableSessionExpired.value = false
        mutableIsAuthenticated.value = true
    }

    fun onLoggedOut() {
        clearSession()
        mutableSessionExpired.value = false
    }

    /** Called from network threads, by several calls failing at once: only the first one ends the session. */
    fun onUnauthorized() {
        if (!mutableIsAuthenticated.value) return

        clearSession()
        mutableSessionExpired.value = true
    }

    fun acknowledgeExpiry() {
        mutableSessionExpired.value = false
    }

    private fun clearSession() {
        tokenStorage.clear()
        mutablePseudo.value = null
        mutableIsAuthenticated.value = false
        onSessionEnded()
    }
}
