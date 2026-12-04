package com.novelrealm.mobile.data.remote.dto.account

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class RegisterRequestDto(
    val pseudo: String,
    val email: String,
    val password: String,
)

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String,
)

/** The API flattens the fields of the user at the root of the login response, next to `token`, without nesting them. */
@Serializable
data class LoginResponseDto(
    val id: Long,
    val pseudo: String,
    val email: String,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val provider: String? = null,
    val preferences: JsonElement? = null,
    val createdAt: String? = null,
    val token: String,
)
