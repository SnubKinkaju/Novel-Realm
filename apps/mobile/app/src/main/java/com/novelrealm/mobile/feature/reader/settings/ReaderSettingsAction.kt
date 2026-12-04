package com.novelrealm.mobile.feature.reader.settings

import com.novelrealm.mobile.core.data.preferences.ReaderPreferences

sealed interface ReaderSettingsAction {
    data class Update(val transform: (ReaderPreferences) -> ReaderPreferences) : ReaderSettingsAction

    data object Reset : ReaderSettingsAction

    data object Back : ReaderSettingsAction
}
