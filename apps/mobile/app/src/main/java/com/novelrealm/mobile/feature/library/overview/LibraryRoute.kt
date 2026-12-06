package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.novelrealm.mobile.feature.library.shelves.LibraryTaskRoute
import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

/** Where the library leads; in the shell, its bar shows the shell's [bell]. */
data class LibraryNavigation(
    val onOpenNovel: (novelId: Long) -> Unit,
    val onOpenChapter: (Long, Long) -> Unit,
    val onOpenExplore: () -> Unit,
    val onTask: (LibraryTaskRoute) -> Unit,
    val onSelectionChanged: (Boolean) -> Unit = {},
    val scrollToTop: Flow<Unit> = emptyFlow(),
    val bell: () -> NotificationBellSpec? = { null },
)
