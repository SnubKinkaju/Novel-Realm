package com.novelrealm.mobile.feature.appearance.theme

import com.novelrealm.mobile.core.data.preferences.AccentId
import com.novelrealm.mobile.core.data.preferences.AppPreferences
import com.novelrealm.mobile.core.data.preferences.AppThemeChoice
import com.novelrealm.mobile.core.data.preferences.ThemeMode
import com.novelrealm.mobile.core.ui.date.CalendarDateFormat

data class AppearanceUiState(
    val themeMode: ThemeMode,
    val accent: AccentId,
    val choice: AppThemeChoice = AppThemeChoice(),
    val calendarFormat: CalendarDateFormat = CalendarDateFormat.SYSTEM,
)

internal fun AppPreferences.toAppearanceUiState(): AppearanceUiState =
    AppearanceUiState(themeMode = themeMode, accent = accent, choice = themeChoice, calendarFormat = calendarFormat)
