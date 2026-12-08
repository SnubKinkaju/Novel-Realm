package com.novelrealm.mobile.core.data.account

import com.novelrealm.mobile.core.data.preferences.AppTheme
import com.novelrealm.mobile.core.data.preferences.AppThemeChoice
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TOKEN = "header.payload.signature"

class AuthRepositoryTest {

    private val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
    private val authApi = FakeAuthApi()

    @Test
    fun signingInAppliesTheAccountThemeBeforeOpeningTheShell() = runTest {
        val preferences = PreferencesStore(InMemorySharedPreferences(), backgroundScope) { ApiResult.Success(Unit) }
        val remote = buildJsonObject { put("appTheme", "nord"); put("pureBlack", true) }
        authApi.onLogin = { loginResponse(user(42, "Lectrice").copy(preferences = remote), TOKEN) }

        val repo = AuthRepository(authApi, session, preferences)
        repo.login("lectrice@example.com", "secret")
        assertEquals(AppThemeChoice(AppTheme.NORD, true), preferences.state.value.themeChoice)

        preferences.onSessionEnded()
        authApi.onLogin = { loginResponse(user(43, "Voisin"), TOKEN) }
        repo.login("voisin@example.com", "secret")
        assertEquals(AppThemeChoice(), preferences.state.value.themeChoice)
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
