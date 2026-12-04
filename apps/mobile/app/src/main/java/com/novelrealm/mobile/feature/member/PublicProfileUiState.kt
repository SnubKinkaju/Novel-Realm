package com.novelrealm.mobile.feature.member

import com.novelrealm.client.model.UserResponse

data class PublicProfileUiState(
    val isLoading: Boolean = true,
    val user: UserResponse? = null,
    val error: String? = null,
)

internal fun PublicProfileUiState.loading(): PublicProfileUiState = copy(isLoading = true, error = null)

internal fun PublicProfileUiState.loaded(user: UserResponse): PublicProfileUiState =
    copy(isLoading = false, user = user)

internal fun PublicProfileUiState.failed(message: String): PublicProfileUiState =
    copy(isLoading = false, error = message)
