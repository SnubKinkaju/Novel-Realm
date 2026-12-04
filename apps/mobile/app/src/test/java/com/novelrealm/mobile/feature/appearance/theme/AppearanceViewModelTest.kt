package com.novelrealm.mobile.feature.appearance.theme

import com.novelrealm.mobile.core.data.preferences.AccentId
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.preferences.ThemeMode
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AppearanceViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun aChoiceIsKeptByTheStoreTheRootThemeObserves() = runTest {
        val store = newStore()
        val viewModel = AppearanceViewModel(store)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.onAction(AppearanceAction.SelectThemeMode(ThemeMode.DARK))
        viewModel.onAction(AppearanceAction.SelectAccent(AccentId.entries.last()))

        val expected = AppearanceUiState(themeMode = ThemeMode.DARK, accent = AccentId.entries.last())
        assertEquals(expected, viewModel.uiState.value)
        assertEquals(ThemeMode.DARK, store.state.value.themeMode)
        assertEquals(AccentId.entries.last(), store.state.value.accent)
    }

    @Test
    fun theScreenOpensOnTheSavedChoice() = runTest {
        val store = newStore().apply { setThemeMode(ThemeMode.LIGHT) }

        assertEquals(ThemeMode.LIGHT, AppearanceViewModel(store).uiState.value.themeMode)
    }

    private fun TestScope.newStore() =
        PreferencesStore(InMemorySharedPreferences(), backgroundScope) { ApiResult.Success(Unit) }
}
