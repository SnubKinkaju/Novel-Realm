package com.novelrealm.mobile.app.shell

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.novelrealm.mobile.feature.account.security.AccountRoute
import com.novelrealm.mobile.feature.appearance.theme.AppearanceRoute
import com.novelrealm.mobile.feature.explore.catalog.ExploreNavigation
import com.novelrealm.mobile.feature.explore.catalog.ExploreRoute
import com.novelrealm.mobile.feature.explore.catalog.ExploreScreen
import com.novelrealm.mobile.feature.history.HistoryNavigation
import com.novelrealm.mobile.feature.history.HistoryRoute
import com.novelrealm.mobile.feature.history.HistoryScreen
import com.novelrealm.mobile.feature.inbox.overview.InboxRoute
import com.novelrealm.mobile.feature.library.overview.LibraryNavigation
import com.novelrealm.mobile.feature.library.overview.LibraryRoute
import com.novelrealm.mobile.feature.library.overview.LibraryScreen
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.feature.profile.edit.EditProfileRoute
import com.novelrealm.mobile.feature.profile.overview.ProfileNavigation
import com.novelrealm.mobile.feature.profile.overview.ProfileRoute
import com.novelrealm.mobile.feature.profile.overview.ProfileScreen
import com.novelrealm.mobile.feature.quote.myquotes.MyQuotesRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsRoute

private const val MAXIMUM_SHOWN_BADGE = 9L
private const val OVERFLOWING_BADGE_TEXT = "9+"

/**
 * The tab shell: the bottom bar over an inner navigation between the tabs.
 *
 * The unread count lives here, at the root of the shell, because three places show it: the bell of the library, the
 * badge of the Profile tab and the Activity row of the profile. One count keeps them from contradicting each other.
 */
@Composable
fun ShellScreen(
    navigation: ShellNavigation,
    modifier: Modifier = Modifier,
    viewModel: NotificationBellViewModel = viewModel(factory = NotificationBellViewModel.Factory),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val bell by viewModel.uiState.collectAsStateWithLifecycle()

    // The count may have changed on a switch of tab or on the way back from a full-screen screen, which recomposes the
    // shell: the server is asked then, rather than polled.
    LaunchedEffect(currentDestination?.route) {
        viewModel.onAction(NotificationBellAction.Refresh)
    }

    // Back from another app, the shade among them, where the user may have opened or dismissed notifications.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onAction(NotificationBellAction.Refresh)
    }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            ShellNavigationBar(
                currentDestination = currentDestination,
                unreadNotifications = bell.unreadCount,
                onSelect = { destination -> navController.navigateToTab(destination) },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.Library.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            tabDestinations(navigation = navigation, unreadNotifications = bell.unreadCount)
        }
    }
}

private fun NavGraphBuilder.tabDestinations(navigation: ShellNavigation, unreadNotifications: Long) {
    val onOpenNovel: (Long) -> Unit = { novelId -> navigation.onOpen(NovelDetailRoute(novelId)) }

    composable<LibraryRoute> {
        LibraryScreen(
            navigation = LibraryNavigation(
                onOpenNovel = onOpenNovel,
                onOpenNotifications = { navigation.onOpen(InboxRoute) },
            ),
            unreadNotifications = unreadNotifications,
        )
    }

    composable<ExploreRoute> {
        ExploreScreen(navigation = ExploreNavigation(onOpenNovel = onOpenNovel))
    }

    composable<HistoryRoute> {
        HistoryScreen(
            navigation = HistoryNavigation(
                onOpenReader = { novelId, chapterId -> navigation.onOpen(ReaderRoute(novelId, chapterId)) },
            ),
        )
    }

    composable<ProfileRoute> {
        ProfileScreen(navigation = profileNavigation(navigation), unreadNotifications = unreadNotifications)
    }
}

private fun profileNavigation(navigation: ShellNavigation) = ProfileNavigation(
    onLogout = navigation.onLogout,
    onEditProfile = { navigation.onOpen(EditProfileRoute) },
    onOpenAccount = { navigation.onOpen(AccountRoute) },
    onOpenMyQuotes = { navigation.onOpen(MyQuotesRoute) },
    // The very page the bell of the library opens: one page with two doors, since a second screen would drift apart.
    onOpenActivity = { navigation.onOpen(InboxRoute) },
    onOpenAppearance = { navigation.onOpen(AppearanceRoute) },
    onOpenReaderSettings = { navigation.onOpen(ReaderSettingsRoute) },
)

private fun NavHostController.navigateToTab(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }

        launchSingleTop = true
        restoreState = true
    }
}

private fun NavDestination?.isTab(destination: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(destination.route::class) } == true

@Composable
private fun ShellNavigationBar(
    currentDestination: NavDestination?,
    unreadNotifications: Long,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(modifier = modifier) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = currentDestination.isTab(destination)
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
