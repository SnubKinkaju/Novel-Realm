package com.novelrealm.mobile.feature.account.signout

/**
 * The steps of a sign-out: asked, with or without removing this phone's data, then confirmed, tried again while
 * changes wait, or dropped.
 */
sealed interface SignOutAction {
    data class Start(val removeData: Boolean) : SignOutAction

    data object Confirm : SignOutAction

    data object Retry : SignOutAction

    data object Dismiss : SignOutAction
}
