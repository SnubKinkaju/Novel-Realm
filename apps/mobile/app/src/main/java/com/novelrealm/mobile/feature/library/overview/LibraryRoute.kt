package com.novelrealm.mobile.feature.library.overview

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import com.novelrealm.mobile.core.ui.selection.TabSelection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.novelrealm.mobile.feature.library.shelves.LibraryTaskRoute
import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute : NavKey

/** Where the library leads; in the shell, its bar shows the shell's [bell]. */
data class LibraryNavigation(
    val onOpenNovel: (novelId: Long) -> Unit,
    val onOpenChapter: (Long, Long) -> Unit,
    val onOpenExplore: () -> Unit,
    val onTask: (LibraryTaskRoute) -> Unit,
    /** Mihon's migration of the novels selected. */
    val onMigrate: (novelIds: List<Long>) -> Unit = {},
    val selection: TabSelection = TabSelection(),
    val scrollToTop: Flow<Unit> = emptyFlow(),
    val bell: () -> NotificationBellSpec? = { null },
)
