package com.novelrealm.mobile.feature.settings.blocked

import kotlinx.serialization.Serializable

@Serializable
data object BlockedMembersRoute

data class BlockedMembersNavigation(val onBack: () -> Unit, val onProfile: (Long) -> Unit)
