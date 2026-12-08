package com.novelrealm.mobile.feature.library.header

import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import com.novelrealm.mobile.feature.library.overview.LibraryAction

internal data class LibraryHeaderActions(val change: (String?) -> Unit, val filter: () -> Unit,
    val send: (LibraryAction) -> Unit, val bell: () -> NotificationBellSpec? = { null })
