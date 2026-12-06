// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.shell

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.novelrealm.mobile.app.recents.RecentsNavigation
import com.novelrealm.mobile.app.recents.RecentsRoute
import com.novelrealm.mobile.app.recents.RecentsScreen
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.enter
import com.novelrealm.mobile.core.designsystem.motion.exit
import com.novelrealm.mobile.core.designsystem.spacing.isTabletLayout
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import com.novelrealm.mobile.feature.explore.catalog.ExploreNavigation
import com.novelrealm.mobile.feature.explore.catalog.ExploreRoute
import com.novelrealm.mobile.feature.explore.catalog.ExploreScreen
import com.novelrealm.mobile.feature.history.overview.HistoryNavigation
import com.novelrealm.mobile.feature.library.overview.LibraryNavigation
import com.novelrealm.mobile.feature.library.overview.LibraryRoute
import com.novelrealm.mobile.feature.library.overview.LibraryScreen
import com.novelrealm.mobile.feature.library.shelves.LibraryTaskNavigation
import com.novelrealm.mobile.feature.library.shelves.LibraryTaskRoute
import com.novelrealm.mobile.feature.library.shelves.LibraryTaskScreen
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.feature.profile.overview.ProfileRoute
import com.novelrealm.mobile.feature.profile.overview.ProfileScreen
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.updates.overview.UpdatesNavigation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map

@Composable
fun ShellScreen(
    navigation: ShellNavigation,
    motion: NrMotion,
    modifier: Modifier = Modifier,
    viewModel: ShellViewModel = viewModel(factory = ShellViewModel.Factory),
) {
    val navController = rememberNavController()
    var selecting by rememberSaveable { mutableStateOf(false) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val shell by viewModel.uiState.collectAsStateWithLifecycle()

    ReleaseOnDispose(navController)
    ShellChecks(navController, viewModel::onAction)

    val rail = isTabletLayout()
    val showNavigation = currentDestination.showsTabBar(selecting) && !keyboardOpen()
    val selected = TopLevelDestination.entries.firstOrNull { currentDestination.isTab(it) } ?:
        TopLevelDestination.Library
    val unread = rememberUpdatedState(shell.unreadCount)
    val bell = rememberUpdatedState(remember(shell.unreadCount, navigation) {
        inboxBell(shell.unreadCount, navigation.onOpen)
    })

    val messages = rememberUpdatedState(shell.messageUnread)
    val requests = remember { TopLevelDestination.entries.associateWith { MutableSharedFlow<Unit>(
        extraBufferCapacity = 1) } }
    val account = AvatarIdentity(shell.accountId, shell.pseudo, shell.avatarUrl)
    val bar: @Composable () -> Unit = {
        ShellNavigationBar(selected, account, ShellBarStyle(rail = rail, messages = shell.messageUnread > 0)) { tab ->
            navController.selectTab(selected, tab) { requests.getValue(tab).tryEmit(Unit) }
        }
    }

    val frame = NrFrame.Tab(bottomBar = if (showNavigation && !rail) bar else null)
    FeedRequestEffect(navigation, navController)

    NrScreen(frame, modifier = modifier) { innerPadding ->
        Row(Modifier.fillMaxSize().padding(innerPadding)) {
            if (showNavigation && rail) bar()
            ShellNavHost(navController, navigation, ShellTabs({ unread.value }, requests::getValue,
                { selecting = it }, { bell.value }, { messages.value }), motion)
        }
    }
}

/**
 * The count may have changed on a switch of tab, and on a return to the shell: from another app, the shade among them,
 * or from a full-screen screen. The resume covers the first destination, so only the later ones ask again. The stream
 * of messages is followed while the shell is resumed.
 */
@Composable
private fun ShellChecks(controller: NavHostController, onAction: (ShellAction) -> Unit) {
    val current by rememberUpdatedState(onAction)

    LaunchedEffect(controller) {
        controller.currentBackStackEntryFlow.map { it.destination.route }.distinctUntilChanged().drop(1)
            .collect { current(ShellAction.RefreshBell) }
    }

    LifecycleResumeEffect(controller) {
        current(ShellAction.RefreshBell)
        current(ShellAction.Watch)
        onPauseOrDispose { current(ShellAction.Unwatch) }
    }
}

/**
 * Navigation 2.8 leaves the controller of a NavHost observing the lifecycle of the entry that hosted it once the
 * NavHost leaves. The shell's entry lives as long as the activity, so each return from a full-screen screen would keep
 * the previous controller and its back stack: a destroyed owner takes that observer away.
 */
@Composable
private fun ReleaseOnDispose(controller: NavHostController) = DisposableEffect(controller) {
    onDispose { controller.setLifecycleOwner(DestroyedOwner()) }
}

private class DestroyedOwner : LifecycleOwner {
    override val lifecycle = LifecycleRegistry(this).apply {
        currentState = Lifecycle.State.CREATED
        currentState = Lifecycle.State.DESTROYED
    }
}

@Composable
private fun RowScope.ShellNavHost(controller: NavHostController, navigation: ShellNavigation, tabs: ShellTabs,
    motion: NrMotion) {
    val axis = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1

    NavHost(
        navController = controller,
        startDestination = TopLevelDestination.Library.route,
        modifier = Modifier.weight(1f),
        enterTransition = { motion.enter(axis * tabDirection(initialState.destination, targetState.destination)) },
        exitTransition = { motion.exit(axis * tabDirection(initialState.destination, targetState.destination)) },
    ) {
        libraryTasks(controller)
        tabDestinations(navigation = navigation, tabs = tabs, controller = controller, motion = motion)
    }
}

/** Use the library entry's scope so opening another task preserves the selection and server versions. */
private fun NavGraphBuilder.libraryTasks(controller: NavHostController) {
    composable<LibraryTaskRoute> { entry ->
        val library = remember(entry) { controller.getBackStackEntry(LibraryRoute) }
        val navigation = LibraryTaskNavigation(
            onBack = { controller.popBackStack() },
            onOpen = { task -> controller.navigate(LibraryTaskRoute(task)) },
        )

        CompositionLocalProvider(LocalViewModelStoreOwner provides library) {
            LibraryTaskScreen(entry.toRoute(), navigation)
        }
    }
}

private fun NavGraphBuilder.tabDestinations(
    navigation: ShellNavigation,
    tabs: ShellTabs,
    controller: NavHostController,
    motion: NrMotion,
) {
    val onOpenNovel: (Long) -> Unit = { novelId -> navigation.onOpen(NovelDetailRoute(novelId)) }

    val openExplore = { controller.navigateToTab(TopLevelDestination.Explore) }

    composable<LibraryRoute> {
        motion.LibraryScreen(
            navigation = LibraryNavigation(
                onOpenNovel = onOpenNovel,
                onOpenChapter = { novel, chapter -> navigation.onOpen(ReaderRoute(novel, chapter)) },
                onOpenExplore = openExplore,
                onTask = { route -> controller.navigate(route) { launchSingleTop = true } },
                onSelectionChanged = tabs.selection,
                scrollToTop = tabs.topRequest(TopLevelDestination.Library),
                bell = tabs.bell,
            ),
            unreadNotifications = tabs.unread(),
        )
    }

    composable<RecentsRoute> {
        val openReader = { novel: Long, chapter: Long -> navigation.onOpen(ReaderRoute(novel, chapter)) }

        RecentsScreen(RecentsNavigation(
            updates = UpdatesNavigation(onOpenNovel, openReader, onSelectionChanged = tabs.selection),
            history = HistoryNavigation(openReader, onOpenNovel, openExplore, bell = tabs.bell),
            scrollToTop = tabs.topRequest(TopLevelDestination.Recents),
            bell = tabs.bell,
        ))
    }

    composable<ExploreRoute> {
        ExploreScreen(navigation = ExploreNavigation(
            onOpenNovel, onOpenReader = { id -> navigation.onOpen(PublicProfileRoute(id)) },
            onEditShelves = { controller.navigate(LibraryTaskRoute.Manage) },
                scrollToTop = tabs.topRequest(TopLevelDestination.Explore),
            bell = tabs.bell,
        ))
    }

    feedDestinations(navigation.onOpen, tabs.topRequest(TopLevelDestination.Feed), tabs.bell, tabs.messages)

    composable<ProfileRoute> {
        ProfileScreen(navigation = profileNavigation(navigation.onOpen).copy(scrollToTop = tabs.topRequest(
            TopLevelDestination.Profile), bell = tabs.bell))
    }
}

/** What the shell hands its tabs: the counts, the requests to go to the top, and the bell and the unread messages. */
private data class ShellTabs(val unread: () -> Long, val topRequest: (TopLevelDestination) -> Flow<Unit>,
    val selection: (Boolean) -> Unit, val bell: () -> NotificationBellSpec?, val messages: () -> Long)

/** Shows the Fil when a screen over the shell asks for it, as a post published from La Forge does. */
@Composable
private fun FeedRequestEffect(navigation: ShellNavigation, controller: NavHostController) {
    val requested by navigation.feedRequest.collectAsStateWithLifecycle()

    LaunchedEffect(requested) {
        if (requested) {
            controller.navigateToTab(TopLevelDestination.Feed)
            navigation.feedShown()
        }
    }
}

/** The bottom bar leaves while the keyboard is up, so a reply bar sits on the keyboard rather than above the bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun keyboardOpen(): Boolean = WindowInsets.isImeVisible

private fun NavDestination?.showsTabBar(selecting: Boolean): Boolean = when {
    this == null -> true
    hasRoute<LibraryRoute>() || hasRoute<RecentsRoute>() -> !selecting
    else -> !hasRoute<LibraryTaskRoute>()
}
