package com.novelrealm.mobile.app.shell

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.mobile.feature.explore.catalog.ExploreRoute
import com.novelrealm.mobile.feature.history.HistoryRoute
import com.novelrealm.mobile.feature.library.overview.LibraryRoute
import com.novelrealm.mobile.feature.profile.overview.ProfileRoute

enum class TopLevelDestination(
    val route: Any,
    val label: String,
    val icon: ImageVector,
) {
    Library(route = LibraryRoute, label = "Bibliothèque", icon = Icons.Filled.CollectionsBookmark),
    Explore(route = ExploreRoute, label = "Explorer", icon = Icons.Filled.Explore),
    History(route = HistoryRoute, label = "Historique", icon = Icons.Filled.History),
    Profile(route = ProfileRoute, label = "Profil", icon = Icons.Filled.Person),
}
