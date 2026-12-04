package com.novelrealm.mobile.app.shell

sealed interface NotificationBellAction {

    data object Refresh : NotificationBellAction
}
