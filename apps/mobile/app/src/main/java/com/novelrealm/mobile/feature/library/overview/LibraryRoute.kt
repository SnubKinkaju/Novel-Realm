package com.novelrealm.mobile.feature.library.overview

import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

/** Where the library leads: a novel's page, and the notifications its bell opens. */
data class LibraryNavigation(
    val onOpenNovel: (novelId: Long) -> Unit,
    val onOpenNotifications: () -> Unit,
)
