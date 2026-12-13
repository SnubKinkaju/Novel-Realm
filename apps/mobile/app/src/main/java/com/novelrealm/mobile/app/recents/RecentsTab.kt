package com.novelrealm.mobile.app.recents

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec

/** The two lists of « Récents », in the order of their pages; the first is the one « Récents » opens on. */
internal enum class RecentsTab(val label: Int) {
    Updates(R.string.app_recents_new_chapters_label),
    History(R.string.app_recents_history_label),
}

/**
 * The pager of « Récents », the part of the bar each page handed over, the mode a page holds, if any, and the shell's
 * bell.
 */
internal data class RecentsBarSpec(
    val pager: PagerState,
    val bars: Map<RecentsTab, NrPageBar>,
    val mode: (@Composable () -> Unit)?,
    val bell: () -> NotificationBellSpec? = { null },
)

internal val NoInsets = WindowInsets(0, 0, 0, 0)
