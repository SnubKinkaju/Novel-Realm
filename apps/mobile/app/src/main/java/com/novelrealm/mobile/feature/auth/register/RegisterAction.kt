package com.novelrealm.mobile.feature.auth.register

sealed interface RegisterAction {

    data class Submit(val pseudo: String, val email: String, val password: String) : RegisterAction

    data object OpenLogin : RegisterAction
}
