package com.novelrealm.mobile.app.shell

import kotlinx.serialization.Serializable

@Serializable
data object ShellRoute

/** [onOpen] opens a route of the root navigation full screen over the shell, such as a novel or the inbox. */
data class ShellNavigation(
    val onLogout: () -> Unit,
    val onOpen: (route: Any) -> Unit,
)
