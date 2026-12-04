package com.novelrealm.mobile.ui.appearance

import androidx.lifecycle.ViewModel
import com.novelrealm.mobile.data.local.AccentId
import com.novelrealm.mobile.data.local.AppPreferences
import com.novelrealm.mobile.data.local.PreferencesStore
import com.novelrealm.mobile.data.local.ThemeMode
import kotlinx.coroutines.flow.StateFlow

/** The theme mode and the accent of the app: the root theme observes the same store, so a choice applies at once. */
class AppearanceViewModel(private val preferencesStore: PreferencesStore) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = preferencesStore.state

    fun selectThemeMode(mode: ThemeMode) = preferencesStore.setThemeMode(mode)

    fun selectAccent(accent: AccentId) = preferencesStore.setAccent(accent)
}
