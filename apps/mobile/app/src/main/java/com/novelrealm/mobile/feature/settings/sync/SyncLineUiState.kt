package com.novelrealm.mobile.feature.settings.sync

/**
 * The quiet line of the sync at the top of the Settings: shown only while an account is signed in, when the last sync
 * succeeded ([lastSyncAt], null before the first), how many changes wait and how many the server refused.
 */
internal data class SyncLineUiState(
    val visible: Boolean = false,
    val lastSyncAt: Long? = null,
    val pending: Long = 0,
    val refused: Long = 0,
    val failing: Boolean = false,
)
