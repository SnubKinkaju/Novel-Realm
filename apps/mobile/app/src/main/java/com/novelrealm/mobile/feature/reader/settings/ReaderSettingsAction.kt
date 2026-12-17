package com.novelrealm.mobile.feature.reader.settings

import com.novelrealm.client.model.SpoilerMode
import com.novelrealm.mobile.core.preference.reader.ReaderSettings

sealed interface ReaderSettingsAction {
    data class Update(val transform: (ReaderSettings) -> ReaderSettings) : ReaderSettingsAction

    data object Reset : ReaderSettingsAction

    data class ResolveReset(val id: Long, val undo: Boolean) : ReaderSettingsAction

    data class Spoilers(val mode: SpoilerMode) : ReaderSettingsAction

    data class PrivateReading(val enabled: Boolean) : ReaderSettingsAction

    data object Back : ReaderSettingsAction
}
