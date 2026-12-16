package com.novelrealm.mobile.feature.settings.cleardatabase

import com.novelrealm.mobile.core.data.sourcedb.SourceWithCount
import com.novelrealm.mobile.core.designsystem.notice.NrNotice

/**
 * Mihon's « Clear database »: the sources that have novels outside the library and their number, those chosen, whether
 * the novels the member started reading are kept, and whether the deletion waits for a confirmation or runs.
 */
internal data class ClearDatabaseUiState(
    val isLoading: Boolean = true,
    val items: List<SourceWithCount> = emptyList(),
    val selection: Set<Long> = emptySet(),
    val keepRead: Boolean = true,
    val confirming: Boolean = false,
    val clearing: Boolean = false,
    val notices: List<NrNotice> = emptyList(),
)
