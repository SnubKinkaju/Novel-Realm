package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.api.AuthApi
import com.novelrealm.client.model.LoginRequest
import com.novelrealm.client.model.LoginResponse
import com.novelrealm.client.model.RegisterRequest
import com.novelrealm.client.model.UserResponse

/**
 * An [AuthApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeAuthApi : AuthApi {

    var onRegister: suspend (RegisterRequest) -> UserResponse = { throw UnsupportedOperationException() }
    var onLogin: suspend (LoginRequest) -> LoginResponse = { throw UnsupportedOperationException() }
    var onLogout: suspend () -> Unit = {}

    override suspend fun register(registerRequest: RegisterRequest): UserResponse = onRegister(registerRequest)

    override suspend fun login(loginRequest: LoginRequest): LoginResponse = onLogin(loginRequest)

    override suspend fun logout() = onLogout()
}
