package com.novelrealm.mobile.app.notify.permission

sealed interface NotificationPermissionAction {

    /** The request went to Android: it is not made again in this session, whatever the user answers. */
    data object Asked : NotificationPermissionAction
}
