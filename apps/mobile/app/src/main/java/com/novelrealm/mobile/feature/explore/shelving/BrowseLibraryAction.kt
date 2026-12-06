package com.novelrealm.mobile.feature.explore.shelving

import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNotice

internal data class ShelfPicker(val book: Long, val choices: ShelfChoices, val saving: Boolean = false)

internal data class BrowseLibraryUiState(val ids: Set<Long> = emptySet(), val picker: ShelfPicker? = null,
    val notices: List<NrNotice> = emptyList())

internal sealed interface BrowseLibraryAction {
    data object Refresh : BrowseLibraryAction
    data object Dismiss : BrowseLibraryAction
    data class Toggle(val id: Long) : BrowseLibraryAction
    data class Choose(val shelves: List<Long>) : BrowseLibraryAction
    data class Finish(val key: String) : BrowseLibraryAction
}

internal data class BrowseMembership(val ids: Set<Long>, val notices: NrNoticeQueue, val toggle: (Long, String) -> Unit)
