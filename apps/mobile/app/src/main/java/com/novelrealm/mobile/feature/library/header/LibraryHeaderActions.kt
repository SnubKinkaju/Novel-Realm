package com.novelrealm.mobile.feature.library.header

import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec

/**
 * What the bar of the library does: its search, its filter sheet, the entries of its overflow, and the selection's
 * own actions. A null update hides its entry, until the library update runs on the phone.
 */
internal data class LibraryHeaderActions(
    val search: (String?) -> Unit,
    val filter: () -> Unit,
    val openRandom: () -> Unit,
    val editCategories: () -> Unit,
    val openDownloadQueue: () -> Unit,
    val selection: LibrarySelectionActions,
    val updateLibrary: (() -> Unit)? = null,
    val updateCategory: (() -> Unit)? = null,
    val bell: () -> NotificationBellSpec? = { null },
)

/** The selection bar's actions: leave the selection, select all the category shown, or invert its selection. */
internal data class LibrarySelectionActions(val clear: () -> Unit, val selectAll: () -> Unit, val invert: () -> Unit)
