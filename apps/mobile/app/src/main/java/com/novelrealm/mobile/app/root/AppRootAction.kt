package com.novelrealm.mobile.app.root

sealed interface AppRootAction {

    data object SignOut : AppRootAction
}
