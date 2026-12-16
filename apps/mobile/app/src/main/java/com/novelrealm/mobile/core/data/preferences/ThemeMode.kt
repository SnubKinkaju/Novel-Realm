package com.novelrealm.mobile.core.data.preferences

import androidx.annotation.StringRes
import com.novelrealm.mobile.R

// The ids are those of the web client (apps/web/src/features/profile/preferences.ts), which the account keeps: a
// setting changed on one side must be read by the other.

enum class ThemeMode(val id: String, @param:StringRes val label: Int) {
    SYSTEM("system", R.string.kit_theme_system_default_label),
    LIGHT("light", R.string.kit_theme_light_label),
    DARK("dark", R.string.kit_theme_dark_label);

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class AccentId(val id: String, @param:StringRes val label: Int) {
    CRIMSON("crimson", R.string.kit_theme_crimson_label),
    EMBER("ember", R.string.kit_theme_ember_label),
    AMBER("amber", R.string.kit_theme_amber_label),
    EMERALD("emerald", R.string.kit_theme_emerald_label),
    AZURE("azure", R.string.kit_theme_azure_label),
    VIOLET("violet", R.string.kit_theme_violet_label);

    companion object {
        val DEFAULT = CRIMSON

        fun fromId(id: String?): AccentId = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
