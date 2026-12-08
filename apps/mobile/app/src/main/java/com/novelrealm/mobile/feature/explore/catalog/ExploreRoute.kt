package com.novelrealm.mobile.feature.explore.catalog

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.Serializable

@Serializable
data object ExploreRoute : NavKey

/** Where Explorer leads; in the shell, its bar shows the shell's [bell]. */
data class ExploreNavigation(
    val onOpenNovel: (Long) -> Unit,
    val onOpenReader: (Long) -> Unit,
    val onEditShelves: () -> Unit,
    val scrollToTop: Flow<Unit> = emptyFlow(),
    val bell: () -> NotificationBellSpec? = { null },
)
