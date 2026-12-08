package com.novelrealm.mobile.feature.settings.blocked

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object BlockedMembersRoute : NavKey

data class BlockedMembersNavigation(val onBack: () -> Unit, val onProfile: (Long) -> Unit)
