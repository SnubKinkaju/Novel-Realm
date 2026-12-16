package com.novelrealm.mobile.feature.account.security

sealed interface AccountAction {

    data class EditPasswordForm(val form: PasswordForm) : AccountAction

    data object EditProfile : AccountAction

    data object ChangePassword : AccountAction

    data object DeleteAccount : AccountAction

    data object Refresh : AccountAction

    data object DismissSuccess : AccountAction

    data object DismissDeleteError : AccountAction

    data object Logout : AccountAction

    data object LogoutAndRemove : AccountAction
}
