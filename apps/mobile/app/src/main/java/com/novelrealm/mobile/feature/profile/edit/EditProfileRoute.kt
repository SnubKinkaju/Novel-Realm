package com.novelrealm.mobile.feature.profile.edit

import kotlinx.serialization.Serializable

@Serializable
data object EditProfileRoute

/** [onBack] also runs once the pseudo and the bio are saved: the screen closes then. */
data class EditProfileNavigation(val onBack: () -> Unit)
