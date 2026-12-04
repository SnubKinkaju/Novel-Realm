package com.novelrealm.mobile.feature.appearance.theme

import com.novelrealm.mobile.core.data.preferences.AccentId
import com.novelrealm.mobile.core.data.preferences.AppPreferences
import com.novelrealm.mobile.core.data.preferences.ThemeMode

data class AppearanceUiState(
    val themeMode: ThemeMode,
    val accent: AccentId,
)

internal fun AppPreferences.toAppearanceUiState(): AppearanceUiState =
    AppearanceUiState(themeMode = themeMode, accent = accent)
