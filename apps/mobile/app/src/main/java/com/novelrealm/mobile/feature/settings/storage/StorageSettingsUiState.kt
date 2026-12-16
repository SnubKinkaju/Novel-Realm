package com.novelrealm.mobile.feature.settings.storage

import com.novelrealm.mobile.core.data.download.storage.StorageUsage
import com.novelrealm.mobile.core.designsystem.notice.NrNotice

/** What the storage settings show: the usage, measured once the screen opens, and the notices of what was done. */
data class StorageSettingsUiState(
    val usage: StorageUsage? = null,
    val autoClearChapterCache: Boolean = false,
    val notices: List<NrNotice> = emptyList(),
)
