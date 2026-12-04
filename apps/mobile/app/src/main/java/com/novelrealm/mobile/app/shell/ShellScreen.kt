package com.novelrealm.mobile.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.explore.catalog.ExploreScreen
import com.novelrealm.mobile.ui.history.HistoryScreen
import com.novelrealm.mobile.ui.library.LibraryBell
import com.novelrealm.mobile.ui.library.LibraryScreen
import com.novelrealm.mobile.ui.notifications.NotificationBellViewModel
import com.novelrealm.mobile.ui.profile.ProfileNavigation
import com.novelrealm.mobile.ui.profile.ProfileScreen

private const val MAXIMUM_SHOWN_BADGE = 9L
private const val OVERFLOWING_BADGE_TEXT = "9+"

data class ShellNavigation(
    val onLogout: () -> Unit,
    val onNovelClick: (Long) -> Unit,
    val onOpenReader: (novelId: Long, chapterId: Long) -> Unit,
    val onOpenSettings: (route: String) -> Unit,
    val onOpenNotifications: () -> Unit,
)

/**
 * The tab shell: the bottom bar over an inner navigation between the tabs.
 *
 * The unread count lives here, at the root of the shell, because three places show it: the bell of the library, the
 * badge of the Profile tab and the Activity row of the profile. One count keeps them from contradicting each other.
 */
@Composable
fun MainScreen(
    navigation: ShellNavigation,
    modifier: Modifier = Modifier,
    bellViewModel: NotificationBellViewModel = viewModel {
        NotificationBellViewModel(ServiceLocator.notificationRepository)
    },
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val unreadNotifications by bellViewModel.unreadCount.collectAsState()

    // The count may have changed on a switch of tab or on the way back from a full-screen screen, which recomposes the
    // shell: the server is asked then, rather than polled.
    LaunchedEffect(currentRoute) {
        bellViewModel.refresh()
    }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            ShellNavigationBar(
                currentRoute = currentRoute,
                unreadNotifications = unreadNotifications,
                onSelect = { destination -> navController.navigateToTab(destination) },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.Library.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(TopLevelDestination.Library.route) {
                LibraryScreen(
                    onNovelClick = navigation.onNovelClick,
                    bell = LibraryBell(unreadCount = unreadNotifications, onOpen = navigation.onOpenNotifications),
                )
            }

            composable(TopLevelDestination.Explore.route) {
                ExploreScreen(onNovelClick = navigation.onNovelClick)
            }

            composable(TopLevelDestination.History.route) {
                HistoryScreen(onOpenReader = navigation.onOpenReader)
            }

            composable(TopLevelDestination.Profile.route) {
                ProfileScreen(
                    navigation = ProfileNavigation(
                        onLogout = navigation.onLogout,
                        onOpenSettings = navigation.onOpenSettings,
                    ),
                    unreadNotifications = unreadNotifications,
                )
            }
        }
    }
}

private fun NavHostController.navigateToTab(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }

        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun ShellNavigationBar(
    currentRoute: String?,
    unreadNotifications: Long,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(modifier = modifier) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = currentRoute == destination.route
            // The notifications are read from the profile: that is where the badge calls.
            val badge = if (destination == TopLevelDestination.Profile) unreadNotifications else 0L

            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) onSelect(destination) },
                icon = { TabIcon(destination = destination, badge = badge) },
                label = {
                    Text(
                        text = destination.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                alwaysShowLabel = true,
            )
        }
    }
}

// The badge overlaps the corner of the icon: beside it, the tab would shift each time the count appears or goes.
@Composable
private fun TabIcon(destination: TopLevelDestination, badge: Long) {
    Box {
        Icon(destination.icon, contentDescription = destination.label)

        if (badge > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 9.dp, y = (-6).dp)
                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error)
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = if (badge > MAXIMUM_SHOWN_BADGE) OVERFLOWING_BADGE_TEXT else "$badge",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onError,
                    maxLines = 1,
                )
            }
        }
    }
}
