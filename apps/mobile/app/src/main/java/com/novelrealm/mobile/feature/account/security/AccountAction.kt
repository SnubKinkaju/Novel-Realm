package com.novelrealm.mobile.feature.account.security

sealed interface AccountAction {

    data class EditPasswordForm(val form: PasswordForm) : AccountAction

    data object ChangePassword : AccountAction

    data object DeleteAccount : AccountAction

    data object Back : AccountAction
}
