package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import com.novelrealm.mobile.core.ui.selection.TabSelection
import com.novelrealm.mobile.feature.library.grid.LibraryPageEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Opening a library item follows these routes. Tapping the active tab again opens the filters. */
data class LibraryNavigation(
    val onOpenNovel: (novelId: Long) -> Unit,
    val onOpenChapter: (chapterId: Long) -> Unit,
    val onEditCategories: () -> Unit,
    val onOpenDownloadQueue: () -> Unit,
    val onGlobalSearch: (query: String) -> Unit,
    val onMigrate: (novelIds: List<Long>) -> Unit = {},
    val selection: TabSelection = TabSelection(),
    val reselect: Flow<Unit> = emptyFlow(),
    val bell: () -> NotificationBellSpec? = { null },
)

/** What the content of the library reports beyond its pages: the page shown, and a pull to refresh when it has one. */
internal data class LibraryContentEvents(
    val onPage: (LibraryPageEvent) -> Unit,
    val onChangeCurrentPage: (Int) -> Unit,
    val onRefresh: (Category?) -> Unit,
)
