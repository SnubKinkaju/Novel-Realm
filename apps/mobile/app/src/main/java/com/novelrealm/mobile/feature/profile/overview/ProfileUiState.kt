package com.novelrealm.mobile.feature.profile.overview

import com.novelrealm.client.model.UserResponse
import com.novelrealm.client.model.UserStatsResponse
import com.novelrealm.mobile.core.data.preferences.AppPreferences

/** [stats] stay null when they fail to load: the hub shows the account without them. */
data class ProfileUiState(
    val user: UserResponse? = null,
    val stats: UserStatsResponse? = null,
    val preferences: AppPreferences = AppPreferences.DEFAULT,
    val error: String? = null,
) {

    val isLoading: Boolean get() = user == null && error == null
}

internal fun ProfileUiState.refreshing(): ProfileUiState = copy(error = null)

internal fun ProfileUiState.withAccount(account: UserResponse, stats: UserStatsResponse?): ProfileUiState =
    copy(user = account, stats = stats)

internal fun ProfileUiState.failed(message: String): ProfileUiState = copy(error = message)
