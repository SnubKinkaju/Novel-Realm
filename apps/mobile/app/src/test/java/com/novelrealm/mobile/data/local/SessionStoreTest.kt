package com.novelrealm.mobile.data.local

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

    private lateinit var tokenStorage: TokenStorage
    private var endedSessions = 0

    @Before
    fun setUp() {
        val storage = InMemorySharedPreferences()
        tokenStorage = TokenStorage { storage }
        endedSessions = 0
    }

    @Test
    fun aStoredTokenOpensTheSessionAtLaunch() {
        tokenStorage.saveSession(TOKEN, PSEUDO)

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
        assertEquals(TOKEN, tokenStorage.getToken())
        assertEquals(PSEUDO, session.pseudo.value)
    }

    @Test
    fun anUnauthorizedCallEndsTheSessionAndFlagsTheExpiry() {
        val session = signedInSession()

        session.onUnauthorized()

        assertFalse(session.isAuthenticated.value)
        assertTrue(session.sessionExpired.value)
        assertNull(tokenStorage.getToken())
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
        assertFalse(tokenStorage.hasToken())
        assertEquals(1, endedSessions)
    }

    private fun newSession() = SessionStore(tokenStorage, onSessionEnded = { endedSessions++ })

    private fun signedInSession() = newSession().apply { onAuthenticated(TOKEN, PSEUDO) }
}
