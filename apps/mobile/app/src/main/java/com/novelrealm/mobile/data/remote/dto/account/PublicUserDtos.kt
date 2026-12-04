package com.novelrealm.mobile.data.remote.dto.account

import kotlinx.serialization.Serializable

/**
 * The public profile of another user. It is not a [UserDto] on purpose: the public response has neither email nor
 * preferences, and the non-null `UserDto.email` would fail its decoding.
 */
@Serializable
data class PublicUserDto(
    val id: Long,
    val pseudo: String = "",
    val bio: String? = null,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val createdAt: String? = null,
)

/** A suggestion of the mention autocompletion. */
@Serializable
data class UserSearchDto(
    val id: Long,
    val pseudo: String = "",
    val avatarUrl: String? = null,
)
