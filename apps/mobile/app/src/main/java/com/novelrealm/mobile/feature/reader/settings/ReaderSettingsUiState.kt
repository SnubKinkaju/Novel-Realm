package com.novelrealm.mobile.feature.reader.settings

import com.novelrealm.client.model.SpoilerMode
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences

/** [spoilers] is the account's setting of the spoiler gate, null until the server has told it. */
data class ReaderSettingsUiState(
    val preferences: ReaderPreferences = ReaderPreferences.DEFAULT, val resetId: Long? = null,
    val spoilers: SpoilerMode? = null,
) {
    val isDefault: Boolean
        get() = preferences == ReaderPreferences.DEFAULT
}
