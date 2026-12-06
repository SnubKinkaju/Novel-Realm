package com.novelrealm.mobile.core.data.session

import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The single source of truth of the session, shared by the sign-in screens and the network layer.
 *
 * The session can end away from the sign-in screens: any call answered with a 401, once the token expired, makes the
 * network layer call [onUnauthorized]. The entry point of the app observes [isAuthenticated] and brings the user back
 * to the sign-in screen, wherever they were. Every holder of what belongs to the account hears the session start and
 * end through [register].
 */
class SessionStore(private val tokenStore: TokenStore) {

    private val scoped = CopyOnWriteArrayList<SessionScoped>()

    private val mutableIsAuthenticated = MutableStateFlow(tokenStore.isSignedIn())
    val isAuthenticated: StateFlow<Boolean> = mutableIsAuthenticated.asStateFlow()

    private val mutablePseudo = MutableStateFlow(tokenStore.getPseudo())
    val pseudo: StateFlow<String?> = mutablePseudo.asStateFlow()

    private val mutableAccount = MutableStateFlow(signedInAccount())

    /** The account signed in, which names the data it keeps on the device; null when signed out. */
    val account: StateFlow<AccountKey?> = mutableAccount.asStateFlow()

    private val mutableSessionExpired = MutableStateFlow(false)

    /** True only when the session ended on a 401, so that the sign-in screen can say why. */
    val sessionExpired: StateFlow<Boolean> = mutableSessionExpired.asStateFlow()

    /** [store] hears every start and end of a session from now on, and at once the account signed in, if any. */
    fun register(store: SessionScoped) {
        scoped += store
        mutableAccount.value?.let(store::onSessionStarted)
    }

    fun onAuthenticated(token: String, pseudo: String?, userId: Long? = null) {
        tokenStore.saveSession(token, pseudo)
        userId?.let(tokenStore::saveUserId)
        mutablePseudo.value = pseudo
        mutableSessionExpired.value = false

        val account = signedInAccount()

        mutableAccount.value = account
        mutableIsAuthenticated.value = true
        account?.let { started -> scoped.forEach { it.onSessionStarted(started) } }
    }

    /** The id of the signed-in user, which a push names its recipient by; null when the session predates it. */
    fun userId(): Long? = tokenStore.getUserId()

    /**
     * Opens the encrypted token, which the launch no longer waits for: call it off the main thread. A session whose
     * token the Keystore lost ends as an expired one, rather than sending every call without a token.
     */
    fun restore() {
        if (!tokenStore.hasToken()) onUnauthorized()
    }

    fun onLoggedOut() {
        clearSession()
        mutableSessionExpired.value = false
    }

    /**
     * The server deleted [deleted]: the session ends, then the device forgets what it kept of the account. The caller
     * names the account as it was before the deletion, since a call answered 401 in between ends the session first.
     */
    fun onAccountDeleted(deleted: AccountKey? = mutableAccount.value) {
        onLoggedOut()
        deleted?.let { account -> scoped.forEach { it.onAccountDeleted(account) } }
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
        tokenStore.clear()
        mutablePseudo.value = null
        mutableAccount.value = null
        mutableIsAuthenticated.value = false
        scoped.forEach(SessionScoped::onSessionEnded)
    }

    private fun signedInAccount(): AccountKey? =
        if (tokenStore.isSignedIn()) AccountKey.of(tokenStore.getUserId(), tokenStore.getPseudo()) else null
}
