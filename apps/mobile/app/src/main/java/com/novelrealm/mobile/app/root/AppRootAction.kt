package com.novelrealm.mobile.app.root

import com.novelrealm.mobile.app.notify.display.PushTarget

sealed interface AppRootAction {

    data object SignOut : AppRootAction

    /** The user tapped a notification: its target waits for the session, if the user must sign in first. */
    data class OpenNotification(val target: PushTarget) : AppRootAction

    /** The navigation reached the target: the notification is marked read. */
    data class NotificationOpened(val target: PushTarget) : AppRootAction
}
