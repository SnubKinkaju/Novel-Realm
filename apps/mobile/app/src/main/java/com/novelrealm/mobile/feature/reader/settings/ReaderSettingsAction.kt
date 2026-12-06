package com.novelrealm.mobile.feature.reader.settings

import com.novelrealm.client.model.SpoilerMode
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences

sealed interface ReaderSettingsAction {
    data class Update(val transform: (ReaderPreferences) -> ReaderPreferences) : ReaderSettingsAction

    data object Reset : ReaderSettingsAction

    data class ResolveReset(val id: Long, val undo: Boolean) : ReaderSettingsAction

    data class Spoilers(val mode: SpoilerMode) : ReaderSettingsAction

    data object Back : ReaderSettingsAction
}
