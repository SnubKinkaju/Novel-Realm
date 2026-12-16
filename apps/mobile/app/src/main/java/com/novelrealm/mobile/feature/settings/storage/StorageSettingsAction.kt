package com.novelrealm.mobile.feature.settings.storage

sealed interface StorageSettingsAction {
    /** Measure again, as the screen comes back in view. */
    data object Refresh : StorageSettingsAction
    data object DeleteAllDownloads : StorageSettingsAction
    data object ClearChapterCache : StorageSettingsAction
    data class SetAutoClearChapterCache(val on: Boolean) : StorageSettingsAction
    data class NoticeShown(val id: String) : StorageSettingsAction
}
