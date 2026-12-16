package com.novelrealm.mobile.feature.updates.overview

import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.core.ui.selection.TabSelection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Where Updates leads, and what the screen that holds it hands it. */
data class UpdatesNavigation(
    val onOpenNovel: (novelId: Long) -> Unit,
    val onOpenChapter: (chapterId: Long) -> Unit,
    /** Mihon hides the bottom bar while updates are selected. */
    val selection: TabSelection = TabSelection(),
    val scrollToTop: Flow<Unit> = emptyFlow(),
    /** Receives this list's part of the bar of the screen that holds it: the filter, or the selection bar. */
    val onBar: (NrPageBar) -> Unit = {},
    /** Whether the page is on screen. */
    val shown: () -> Boolean = { true },
    /** Starts the update of the whole library, which the pull to refresh asks for; null hides the pull. */
    val onUpdateLibrary: (() -> Unit)? = null,
)
