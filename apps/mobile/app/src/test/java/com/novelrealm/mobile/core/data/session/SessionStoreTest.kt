package com.novelrealm.mobile.core.data.session

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val TOKEN = "header.payload.signature"
private const val PSEUDO = "Lectrice"

class SessionStoreTest {

    private lateinit var tokenStore: TokenStore
    private var endedSessions = 0

    @Before
    fun setUp() {
        val storage = InMemorySharedPreferences()
        tokenStore = TokenStore { storage }
        endedSessions = 0
    }

    @Test
    fun aStoredTokenOpensTheSessionAtLaunch() {
        tokenStore.saveSession(TOKEN, PSEUDO)

        val session = newSession()

        assertTrue(session.isAuthenticated.value)
        assertEquals(PSEUDO, session.pseudo.value)
    }

    @Test
    fun authenticatingStoresTheTokenAndClearsAnExpiry() {
        val session = signedInSession()
        session.onUnauthorized()

        session.onAuthenticated(TOKEN, PSEUDO)

        assertTrue(session.isAuthenticated.value)
        assertFalse(session.sessionExpired.value)
        assertEquals(TOKEN, tokenStore.getToken())
        assertEquals(PSEUDO, session.pseudo.value)
    }

    @Test
    fun anUnauthorizedCallEndsTheSessionAndFlagsTheExpiry() {
        val session = signedInSession()

        session.onUnauthorized()

        assertFalse(session.isAuthenticated.value)
        assertTrue(session.sessionExpired.value)
        assertNull(tokenStore.getToken())
        assertNull(session.pseudo.value)
        assertEquals(1, endedSessions)
    }

    @Test
    fun unauthorizedCallsAfterTheFirstChangeNothing() {
        val session = signedInSession()
        session.onUnauthorized()
        session.acknowledgeExpiry()

        session.onUnauthorized()

        assertFalse(session.sessionExpired.value)
        assertEquals(1, endedSessions)
    }

    @Test
    fun loggingOutEndsTheSessionWithoutAnExpiry() {
        val session = signedInSession()

        session.onLoggedOut()

        assertFalse(session.isAuthenticated.value)
        assertFalse(session.sessionExpired.value)
        assertFalse(tokenStore.hasToken())
        assertEquals(1, endedSessions)
    }

    @Test
    fun theIdOfTheUserLastsAsLongAsTheSession() {
        val session = newSession()
        session.onAuthenticated(TOKEN, PSEUDO, userId = 7)

        assertEquals(7L, newSession().userId())

        session.onLoggedOut()

        assertNull(session.userId())
    }

    @Test
    fun aSessionWhoseTokenWasLostEndsAsExpiredOnceRestored() {
        val identity = InMemorySharedPreferences()
        TokenStore(openSecure = { InMemorySharedPreferences() }, openIdentity = { identity }).saveSession(TOKEN, PSEUDO)

        val tokens = TokenStore(openSecure = { InMemorySharedPreferences() }, openIdentity = { identity })
        val session = SessionStore(tokens)
        assertTrue(session.isAuthenticated.value)

        session.restore()

        assertFalse(session.isAuthenticated.value)
        assertTrue(session.sessionExpired.value)
    }

    @Test
    fun restoringASessionWithItsTokenKeepsIt() {
        val session = signedInSession()

        session.restore()

        assertTrue(session.isAuthenticated.value)
        assertEquals(0, endedSessions)
    }

    private fun newSession() = SessionStore(tokenStore, onSessionEnded = { endedSessions++ })

    private fun signedInSession() = newSession().apply { onAuthenticated(TOKEN, PSEUDO) }
}
