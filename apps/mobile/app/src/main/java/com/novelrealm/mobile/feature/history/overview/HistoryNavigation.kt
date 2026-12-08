package com.novelrealm.mobile.feature.history.overview

import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

data class HistoryNavigation(
    val onOpenReader: (Long, Long) -> Unit,
    val onOpenNovel: (Long) -> Unit,
    val onOpenExplore: () -> Unit,
    val scrollToTop: Flow<Unit> = emptyFlow(),
    /** Receives this list's part of the bar of the screen that holds it: search and clearing, or the open search. */
    val onBar: (NrPageBar) -> Unit = {},
    /** Whether the list is on screen. A page kept composed beside another loads once it first shows, not before. */
    val shown: () -> Boolean = { true },
    /** In the shell, the bell its bar shows. */
    val bell: () -> NotificationBellSpec? = { null },
)
