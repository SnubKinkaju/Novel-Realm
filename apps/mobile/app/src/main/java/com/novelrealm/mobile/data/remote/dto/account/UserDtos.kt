package com.novelrealm.mobile.data.remote.dto.account

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** The signed-in user. [preferences] is the reading settings, a JSON object the app reads and merges itself. */
@Serializable
data class UserDto(
    val id: Long,
    val pseudo: String,
    val email: String,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val provider: String? = null,
    val preferences: JsonElement? = null,
    val createdAt: String? = null,
) {
    val isGoogleAccount: Boolean get() = provider == GOOGLE_PROVIDER
}

private const val GOOGLE_PROVIDER = "GOOGLE"

@Serializable
data class UserStatsDto(
    val chaptersRead: Long = 0,
    val novelsFollowed: Long = 0,
    val novelsCompleted: Long = 0,
    val chaptersFavorited: Long = 0,
    val readingDays: Long = 0,
    val currentStreak: Long = 0,
    val longestStreak: Long = 0,
)

/**
 * A null field is left unchanged by the server, and an empty bio erases it. It must not carry `preferences`: the server
 * tells an absent field from a null one, and a null would erase them; [UpdatePreferencesRequestDto] updates them.
 */
@Serializable
data class UpdateProfileRequestDto(
    val pseudo: String? = null,
    val bio: String? = null,
)

/** The server replaces the preferences as a whole: [preferences] is the complete object, merged by the app. */
@Serializable
data class UpdatePreferencesRequestDto(
    val preferences: JsonObject,
)

@Serializable
data class ChangePasswordRequestDto(
    val currentPassword: String,
    val newPassword: String,
)
