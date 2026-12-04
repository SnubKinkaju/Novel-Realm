package com.novelrealm.mobile.data.remote.api.account

import com.novelrealm.mobile.data.remote.dto.account.LoginRequestDto
import com.novelrealm.mobile.data.remote.dto.account.LoginResponseDto
import com.novelrealm.mobile.data.remote.dto.account.RegisterRequestDto
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {

    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterRequestDto): UserDto

    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequestDto): LoginResponseDto

    @POST("api/auth/logout")
    suspend fun logout()
}
