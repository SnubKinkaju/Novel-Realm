package com.novelrealm.mobile.feature.profile.overview

import com.novelrealm.mobile.core.data.account.FakeProfileApi
import com.novelrealm.mobile.core.data.account.FakeUserStatsApi
import com.novelrealm.mobile.core.data.account.user
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.account.userStats
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.preferences.ThemeMode
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val CHAPTERS_READ = 42L
private val STATS = userStats(chaptersRead = CHAPTERS_READ)
private val ACCOUNT = user(id = 1, pseudo = "Lia", email = "lia@example.org").copy(
    preferences = buildJsonObject { put("themeMode", JsonPrimitive("dark")) },
)

class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var accountFailure: IOException? = null

    private val profileApi = FakeProfileApi().apply {
        onMe = { accountFailure?.let { throw it } ?: ACCOUNT }
        onUpdateMe = { ACCOUNT }
    }

    private val userStatsApi = FakeUserStatsApi().apply { onMyStats = { STATS } }

    private fun TestScope.createViewModel(): ProfileViewModel {
        val preferencesStore = PreferencesStore(InMemorySharedPreferences(), backgroundScope) {
            ApiResult.Success(Unit)
        }

        val repository = userRepository(profileApi = profileApi, userStatsApi = userStatsApi)
        val viewModel = ProfileViewModel(repository, preferencesStore)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        return viewModel
    }

    @Test
    fun refreshShowsTheAccountWithItsStatsAndAppliesItsPreferences() = runTest {
        val viewModel = createViewModel()
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.onAction(ProfileAction.Refresh)

        val uiState = viewModel.uiState.value
        assertEquals(ACCOUNT, uiState.user)
        assertEquals(STATS, uiState.stats)
        assertFalse(uiState.isLoading)
        assertEquals(ThemeMode.DARK, uiState.preferences.themeMode)
    }

    @Test
    fun aFailedRefreshWithNoKnownAccountSaysWhy() = runTest {
        accountFailure = IOException("timeout")

        val viewModel = createViewModel()

        viewModel.onAction(ProfileAction.Refresh)

        assertNull(viewModel.uiState.value.user)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", viewModel.uiState.value.error)
    }
}
