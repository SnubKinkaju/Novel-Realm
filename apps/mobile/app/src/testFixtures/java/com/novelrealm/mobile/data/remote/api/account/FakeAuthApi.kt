package com.novelrealm.mobile.data.remote.api.account

import com.novelrealm.mobile.data.remote.dto.account.LoginRequestDto
import com.novelrealm.mobile.data.remote.dto.account.LoginResponseDto
import com.novelrealm.mobile.data.remote.dto.account.RegisterRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UserDto

/**
 * A [AuthApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeAuthApi : AuthApi {

    var onRegister: suspend (RegisterRequestDto) -> UserDto = { throw UnsupportedOperationException() }
    var onLogin: suspend (LoginRequestDto) -> LoginResponseDto = { throw UnsupportedOperationException() }
    var onLogout: suspend () -> Unit = {}

    override suspend fun register(body: RegisterRequestDto): UserDto = onRegister(body)

    override suspend fun login(body: LoginRequestDto): LoginResponseDto = onLogin(body)

    override suspend fun logout() = onLogout()
}
