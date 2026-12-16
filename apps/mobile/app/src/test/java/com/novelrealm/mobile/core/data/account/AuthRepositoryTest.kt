package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.model.LoginRequest
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TOKEN = "header.payload.signature"

class AuthRepositoryTest {

    private val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
    private val authApi = FakeAuthApi()

    @Test
    fun aRegistrationSignsInWithTheTrimmedNamesAndTheSamePassword() = runTest {
        val logins = mutableListOf<LoginRequest>()
        authApi.onRegister = { user(42, it.pseudo) }
        authApi.onLogin = { request ->
            logins += request
            loginResponse(user(42, "Lectrice"), TOKEN)
        }

        AuthRepository(authApi, session).register(" Lectrice ", " lectrice@example.com ", "secret")

        assertEquals(listOf(LoginRequest(email = "lectrice@example.com", password = "secret")), logins)
        assertEquals("Lectrice", session.pseudo.value)
    }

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
