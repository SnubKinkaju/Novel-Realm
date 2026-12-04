package com.novelrealm.mobile.core.data.account

import com.novelrealm.client.api.ProfileApi
import com.novelrealm.client.api.UserApi
import com.novelrealm.client.api.UserStatsApi
import com.novelrealm.client.model.AuthProviderType
import com.novelrealm.client.model.LoginResponse
import com.novelrealm.client.model.UserResponse
import com.novelrealm.client.model.UserSearchResponse
import com.novelrealm.client.model.UserStatsResponse

private const val CREATED_AT = "2026-01-01T00:00:00Z"

/** The repository over fakes, each replaced by the one a test sets up. */
fun userRepository(
    profileApi: ProfileApi = FakeProfileApi(),
    userApi: UserApi = FakeUserApi(),
    userStatsApi: UserStatsApi = FakeUserStatsApi(),
): UserRepository = UserRepository(profileApi, userApi, userStatsApi)

/** A user signed in with an email, with neither bio, images nor preferences, which a test completes with `copy`. */
fun user(id: Long, pseudo: String, email: String? = null): UserResponse = UserResponse(
    admin = false,
    avatarUrl = null,
    bannerUrl = null,
    bio = null,
    createdAt = CREATED_AT,
    email = email,
    id = id,
    preferences = null,
    provider = AuthProviderType.LOCAL,
    pseudo = pseudo,
)

/** The answer of a login: the fields of [user] and the token of the session. */
fun loginResponse(user: UserResponse, token: String): LoginResponse = LoginResponse(
    admin = user.admin,
    avatarUrl = user.avatarUrl,
    bannerUrl = user.bannerUrl,
    bio = user.bio,
    createdAt = user.createdAt,
    email = user.email,
    id = user.id,
    preferences = user.preferences,
    provider = user.provider,
    pseudo = user.pseudo,
    token = token,
)

/** A suggestion of the mention autocompletion, without an avatar. */
fun mentionCandidate(id: Long, pseudo: String): UserSearchResponse =
    UserSearchResponse(avatarUrl = null, id = id, pseudo = pseudo)

fun userStats(chaptersRead: Long = 0): UserStatsResponse = UserStatsResponse(
    chaptersFavorited = 0,
    chaptersRead = chaptersRead,
    currentStreak = 0,
    longestStreak = 0,
    novelsCompleted = 0,
    novelsFollowed = 0,
    readingDays = 0,
)
