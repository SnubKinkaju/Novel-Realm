package com.novelrealm.mobile.feature.profile.shelf

import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.data.communitybook.CommunityBook
import kotlinx.serialization.Serializable

@Serializable
data class SharedShelfRoute(val userId: Long, val shelfId: Long, val name: String) : NavKey

data class SharedShelfNavigation(val onBack: () -> Unit, val onNovel: (CommunityBook) -> Unit)
