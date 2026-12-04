package com.novelrealm.mobile.core.data.account

import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TOKEN = "header.payload.signature"

class AuthRepositoryTest {

    private val session = SessionStore(TokenStore { InMemorySharedPreferences() })
    private val authApi = FakeAuthApi()

    @Test
    fun aSignInKeepsTheIdOfTheUser() = runTest {
        authApi.onLogin = { loginResponse(user(id = 42, pseudo = "Lectrice"), TOKEN) }

        AuthRepository(authApi, session).login("lectrice@example.com", "secret")

        assertEquals(42L, session.userId())
    }

    @Test
    fun aSignOutUnregistersThePhoneWhileTheSessionStillAuthenticates() = runTest {
        session.onAuthenticated(TOKEN, "Lectrice")

        val signedInAtUnregister = mutableListOf<Boolean>()
        val repository = AuthRepository(authApi, session) { signedInAtUnregister += session.isAuthenticated.value }

        repository.logout()

        assertEquals(listOf(true), signedInAtUnregister)
        assertEquals(false, session.isAuthenticated.value)
    }
}
