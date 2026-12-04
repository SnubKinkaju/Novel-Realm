package com.novelrealm.mobile.feature.reader.settings

import com.novelrealm.mobile.core.data.preferences.ReaderPreferences

data class ReaderSettingsUiState(val preferences: ReaderPreferences = ReaderPreferences.DEFAULT) {
    val isDefault: Boolean
        get() = preferences == ReaderPreferences.DEFAULT
}
