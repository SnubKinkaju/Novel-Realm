package com.novelrealm.mobile.feature.profile.shelf

import kotlinx.serialization.Serializable

@Serializable
data class SharedShelfRoute(val userId: Long, val shelfId: Long, val name: String)

data class SharedShelfNavigation(val onBack: () -> Unit, val onNovel: (Long) -> Unit)
