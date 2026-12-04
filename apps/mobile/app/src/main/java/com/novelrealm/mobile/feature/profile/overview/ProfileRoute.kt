package com.novelrealm.mobile.feature.profile.overview

import kotlinx.serialization.Serializable

@Serializable
data object ProfileRoute

data class ProfileNavigation(
    val onLogout: () -> Unit,
    val onEditProfile: () -> Unit,
    val onOpenAccount: () -> Unit,
    val onOpenMyQuotes: () -> Unit,
    val onOpenActivity: () -> Unit,
    val onOpenAppearance: () -> Unit,
    val onOpenReaderSettings: () -> Unit,
)
