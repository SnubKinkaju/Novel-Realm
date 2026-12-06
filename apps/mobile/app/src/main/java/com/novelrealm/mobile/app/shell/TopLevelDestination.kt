// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.shell

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.enter
import com.novelrealm.mobile.core.designsystem.motion.exit
import com.novelrealm.mobile.core.designsystem.motion.tabEnter
import com.novelrealm.mobile.core.designsystem.motion.tabExit
import com.novelrealm.mobile.core.designsystem.navigation.NavigationBar
import com.novelrealm.mobile.core.designsystem.navigation.NavigationItems
import com.novelrealm.mobile.core.designsystem.navigation.NavigationDestination
import com.novelrealm.mobile.app.recents.RecentsRoute
import com.novelrealm.mobile.core.ui.avatar.AccountTabIcon
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.navigation.isRoute
import com.novelrealm.mobile.feature.explore.catalog.ExploreRoute
import com.novelrealm.mobile.feature.library.overview.LibraryRoute
import com.novelrealm.mobile.feature.profile.overview.ProfileRoute

enum class TopLevelDestination(
    val route: Any,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val outline: androidx.compose.ui.graphics.vector.ImageVector,
) {
    Library(LibraryRoute, "Bibliothèque", Icons.Filled.CollectionsBookmark, Icons.Outlined.CollectionsBookmark),
    Recents(RecentsRoute, "Récents", Icons.Filled.History, Icons.Outlined.History),
    Explore(ExploreRoute, "Explorer", Icons.Filled.Explore, Icons.Outlined.Explore),
    Feed(FeedStack, "Fil", Icons.AutoMirrored.Filled.Article, Icons.AutoMirrored.Outlined.Article),
    Profile(ProfileRoute, "Profil", Icons.Filled.Person, Icons.Outlined.Person),
}

/** The bar of the shell as a [rail] beside the content of a tablet, and whether [messages] wait unread. */
internal data class ShellBarStyle(val rail: Boolean = false, val messages: Boolean = false)

/** The Profil tab shows [account]'s avatar in place of its icons, as Instagram does. */
@Composable
internal fun ShellNavigationBar(selected: TopLevelDestination, account: AvatarIdentity,
    style: ShellBarStyle = ShellBarStyle(), onSelect: (TopLevelDestination) -> Unit) {
    val avatar: @Composable (Boolean) -> Unit = remember(account) { { shown -> AccountTabIcon(account, shown) } }
    val destinations = TopLevelDestination.entries.map { tab ->
        val dot = style.messages && tab == TopLevelDestination.Feed

        NavigationDestination(tab, tab.label, tab.outline, tab.icon,
            badgeDescription = "Messages non lus".takeIf { dot }, dot = dot,
            picture = avatar.takeIf { tab == TopLevelDestination.Profile })
    }

    NavigationBar(NavigationItems(destinations, selected, onSelect), rail = style.rail,
        windowInsets = WindowInsets(0))
}

internal enum class TabMove { Switch, ScrollToTop }

internal fun tabMove(current: TopLevelDestination, target: TopLevelDestination): TabMove =
    if (current != target) TabMove.Switch else TabMove.ScrollToTop

internal fun NavHostController.selectTab(current: TopLevelDestination, target: TopLevelDestination, top: () -> Unit) {
    when (tabMove(current, target)) {
        TabMove.Switch -> navigateToTab(target)
        TabMove.ScrollToTop -> top()
    }
}

internal fun NavHostController.navigateToTab(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }

        launchSingleTop = true
        restoreState = true
    }
}

internal fun NavDestination?.isTab(destination: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.isRoute(destination.route::class) } == true

/** The tab the bar shows as current; a library task, pushed over the library, belongs to it. */
internal fun NavDestination?.selectedTab(): TopLevelDestination =
    TopLevelDestination.entries.firstOrNull { isTab(it) } ?: TopLevelDestination.Library

internal fun tabDirection(from: NavDestination, to: NavDestination): Int {
    val tabs = TopLevelDestination.entries

    return if (tabs.indexOfFirst { to.isTab(it) } >= tabs.indexOfFirst { from.isTab(it) }) 1 else -1
}

private fun NavDestination.tab(): TopLevelDestination? = TopLevelDestination.entries.firstOrNull { isTab(it) }

/** Whether a move goes from one tab to another, rather than to or from a screen pushed inside a tab. */
internal fun switchesTab(from: TopLevelDestination?, to: TopLevelDestination?): Boolean =
    from != null && to != null && from != to

/** As in Mihon, a switch of tab fades through in place, and a screen pushed inside a tab slides along the axis. */
internal fun NrMotion.shellEnter(from: NavDestination, to: NavDestination, axis: Int): EnterTransition =
    if (switchesTab(from.tab(), to.tab())) tabEnter() else enter(axis * tabDirection(from, to))

internal fun NrMotion.shellExit(from: NavDestination, to: NavDestination, axis: Int): ExitTransition =
    if (switchesTab(from.tab(), to.tab())) tabExit() else exit(axis * tabDirection(from, to))
