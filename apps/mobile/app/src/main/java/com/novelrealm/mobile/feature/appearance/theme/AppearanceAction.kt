package com.novelrealm.mobile.feature.appearance.theme

import com.novelrealm.mobile.core.data.preferences.AccentId
import com.novelrealm.mobile.core.data.preferences.ThemeMode

sealed interface AppearanceAction {

    data class SelectThemeMode(val mode: ThemeMode) : AppearanceAction

    data class SelectAccent(val accent: AccentId) : AppearanceAction

    data object Back : AppearanceAction
}
