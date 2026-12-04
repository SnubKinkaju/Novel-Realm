package com.novelrealm.mobile.feature.auth.login

sealed interface LoginAction {

    data class Submit(val email: String, val password: String) : LoginAction

    data object OpenRegister : LoginAction
}
