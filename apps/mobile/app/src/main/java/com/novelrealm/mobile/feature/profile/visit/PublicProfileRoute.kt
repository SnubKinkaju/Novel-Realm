package com.novelrealm.mobile.feature.profile.visit

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.feature.profile.overview.ProfileNavigation
import com.novelrealm.mobile.feature.profile.overview.ProfileScreen
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("com.novelrealm.mobile.feature.member.PublicProfileRoute")
data class PublicProfileRoute(val userId: Long, val preview: Boolean = false,
    val fromConversation: Boolean = false) : NavKey

data class PublicProfileNavigation(val profile: ProfileNavigation)

@Composable
fun PublicProfileScreen(navigation: PublicProfileNavigation, modifier: Modifier = Modifier) {
    ProfileScreen(navigation.profile, modifier)
}
