package com.novelrealm.mobile.app.shell

sealed interface ShellAction {

    data object RefreshBell : ShellAction

    /** Follows the messaging stream while the shell is on screen, for the count of unread conversations. */
    data object Watch : ShellAction

    data object Unwatch : ShellAction
}
