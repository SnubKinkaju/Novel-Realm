package com.novelrealm.mobile.feature.updates.overview

import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.core.ui.selection.TabSelection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

data class UpdatesNavigation(
    val onOpenNovel: (Long) -> Unit,
    val onOpenReader: (novelId: Long, chapterId: Long) -> Unit,
    /** Mihon hides the bottom bar while the updates are selected. */
    val selection: TabSelection = TabSelection(),
    val scrollToTop: Flow<Unit> = emptyFlow(),
    /** Receives this list's part of the bar of the screen that holds it: the refresh, or the selection bar. */
    val onBar: (NrPageBar) -> Unit = {},
)
