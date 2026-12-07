package com.novelrealm.mobile.app.recents

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import com.novelrealm.mobile.feature.history.overview.HistoryNavigation
import com.novelrealm.mobile.feature.updates.overview.UpdatesNavigation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.Serializable

@Serializable
data object RecentsRoute : NavKey

/**
 * The two lists of « Récents » as the shell wires them, the shell's request to bring the shown one to its top, and the
 * bell of its bar.
 */
data class RecentsNavigation(
    val updates: UpdatesNavigation,
    val history: HistoryNavigation,
    val scrollToTop: Flow<Unit> = emptyFlow(),
    val bell: () -> NotificationBellSpec? = { null },
)
