package com.novelrealm.mobile.feature.profile.edit

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.feature.profile.customize.CustomizeNavigation
import kotlinx.serialization.Serializable

@Serializable
data object EditProfileRoute : NavKey

/** [onBack] also runs once the pseudo and the bio are saved: the screen closes then. */
data class EditProfileNavigation(val onBack: () -> Unit, val customize: CustomizeNavigation)
