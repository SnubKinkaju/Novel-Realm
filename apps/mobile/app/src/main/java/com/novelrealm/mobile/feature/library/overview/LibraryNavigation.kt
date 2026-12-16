package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import com.novelrealm.mobile.core.ui.selection.TabSelection
import com.novelrealm.mobile.feature.library.grid.LibraryPageEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Where the library leads. [onUpdate] starts the library update, of one category or of the whole library for null;
 * while it is null, the update's entries and the pull to refresh stay hidden. A new tap on the tab, [reselect], opens
 * the sheet of the filters, as Mihon's does; in the shell, the bar shows the shell's [bell].
 */
data class LibraryNavigation(
    val onOpenNovel: (novelId: Long) -> Unit,
    val onOpenChapter: (chapterId: Long) -> Unit,
    val onEditCategories: () -> Unit,
    val onGlobalSearch: (query: String) -> Unit,
    val onMigrate: (novelIds: List<Long>) -> Unit = {},
    val onUpdate: ((categoryId: Long?) -> Unit)? = null,
    val selection: TabSelection = TabSelection(),
    val reselect: Flow<Unit> = emptyFlow(),
    val bell: () -> NotificationBellSpec? = { null },
)

/** What the content of the library reports beyond its pages: the page shown, and a pull to refresh when it has one. */
internal data class LibraryContentEvents(
    val onPage: (LibraryPageEvent) -> Unit,
    val onChangeCurrentPage: (Int) -> Unit,
    val onRefresh: ((Category?) -> Unit)? = null,
)
