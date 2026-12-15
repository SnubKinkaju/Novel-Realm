// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.shell

import androidx.compose.animation.ContentTransform
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.novelrealm.mobile.app.navigation.explore.exploreNavigation
import com.novelrealm.mobile.app.recents.RecentsNavigation
import com.novelrealm.mobile.app.recents.RecentsRoute
import com.novelrealm.mobile.app.recents.RecentsScreen
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.hidingheader.NrHidingBarState
import com.novelrealm.mobile.core.designsystem.hidingheader.rememberNrHidingBarState
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.spacing.isTabletLayout
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.backstack.TabStacks
import com.novelrealm.mobile.core.ui.backstack.rememberRouteEntries
import com.novelrealm.mobile.core.ui.backstack.rememberTabStacks
import com.novelrealm.mobile.core.ui.navigation.SceneTransition
import com.novelrealm.mobile.core.ui.navigation.SceneTransitions
import com.novelrealm.mobile.core.ui.navigation.StartedNavDisplay
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.core.ui.navigation.topRoute
import com.novelrealm.mobile.core.ui.notification.NotificationBellSpec
import com.novelrealm.mobile.core.ui.selection.TabSelection
import com.novelrealm.mobile.feature.explore.catalog.ExploreRoute
import com.novelrealm.mobile.feature.explore.catalog.ExploreScreen
import com.novelrealm.mobile.feature.explore.migrationconfig.MigrationConfigRoute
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
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.updates.overview.UpdatesNavigation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.drop

/** The first screens of the tabs, in the order of the bar; the library's stays at the bottom of the back stack. */
private val TabRoots: List<NavKey> = TopLevelDestination.entries.map { it.route }

@Composable
fun ShellScreen(
    navigation: ShellNavigation,
    motion: NrMotion,
    modifier: Modifier = Modifier,
    viewModel: ShellViewModel = viewModel(factory = ShellViewModel.Factory),
) {
    val stacks = rememberTabStacks(TabRoots)
    var selecting by rememberSaveable { mutableStateOf(false) }
    val top = stacks.shown.top
    val shell by viewModel.uiState.collectAsStateWithLifecycle()

    ShellChecks(stacks.shown, viewModel::onAction)

    val rail = isTabletLayout()
    val showNavigation = top.showsTabBar(selecting) && !keyboardOpen()
    val selected = selectedTab(top)
    val unread = rememberUpdatedState(shell.unreadCount)
    val bell = rememberUpdatedState(remember(shell.unreadCount, navigation) {
        inboxBell(shell.unreadCount, navigation.onOpen)
    })

    val messages = rememberUpdatedState(shell.messageUnread)
    val requests = remember { TopLevelDestination.entries.associateWith { MutableSharedFlow<Unit>(
        extraBufferCapacity = 1) } }
    val account = AvatarIdentity(shell.accountId, shell.pseudo, shell.avatarUrl)
    val hiding = rememberNrHidingBarState()
    val bar: @Composable () -> Unit = {
        ShellNavigationBar(selected, account, ShellBarStyle(rail = rail, messages = shell.messageUnread > 0)) { tab ->
            stacks.selectTab(selected, tab) { requests.getValue(tab).tryEmit(Unit) }
        }
    }

    val tabs = remember(stacks) {
        val selection = TopLevelDestination.entries.associateWith { tab ->
            TabSelection({ selecting = it }) { selectedTab(stacks.shown.top) == tab }
        }

        ShellTabs({ unread.value }, requests::getValue, selection::getValue, { bell.value }, { messages.value },
            hiding)
    }

    val bottomBar: @Composable () -> Unit = { ShellBottomBar({ stacks.shown.top }, hiding, bar) }
    val frame = NrFrame.Tab(bottomBar = if (showNavigation && !rail) bottomBar else null)
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The shell has no ViewModels" }
    FeedRequestEffect(navigation, stacks)

    NrScreen(frame, modifier = modifier) { innerPadding ->
        Row(Modifier.fillMaxSize().padding(innerPadding)) {
            if (showNavigation && rail) bar()
            ShellDisplay(stacks, ShellGraphInputs(navigation, tabs, motion, owner))
        }
    }
}

/**
 * The count may have changed on a switch of tab, and on a return to the shell: from another app, the shade among them,
 * or from a full-screen screen. The resume covers the first destination, so only the later ones ask again. The stream
 * of messages is followed while the shell is resumed.
 */
@Composable
private fun ShellChecks(stack: RouteStack, onAction: (ShellAction) -> Unit) {
    val current by rememberUpdatedState(onAction)

    LaunchedEffect(stack) {
        snapshotFlow { stack.top::class }.drop(1).collect { current(ShellAction.RefreshBell) }
    }

    LifecycleResumeEffect(stack) {
        current(ShellAction.RefreshBell)
        current(ShellAction.Watch)
        onPauseOrDispose { current(ShellAction.Unwatch) }
    }
}

/**
 * The entries are built once per back stack: rebuilding them, at each new [ShellTabs] or [ShellNavigation], would
 * compose every tab again. Its destinations read the current [inputs] when they compose. Back, predictive back
 * included, leaves a tab for the library, and a library task for its list.
 */
@Composable
private fun RowScope.ShellDisplay(stacks: TabStacks, inputs: ShellGraphInputs) {
    val axis = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val current = rememberUpdatedState(inputs)
    val stack = stacks.shown
    val provider = remember(stacks) {
        entryProvider<NavKey> {
            libraryTasks(stack, current)
            tabDestinations(current, stacks)
        }
    }

    val entries = rememberRouteEntries(stacks.kept, stack.entries, provider)
    val shownKeys = stack.places.map { it.contentKey }
    val shown = remember(entries, shownKeys) { entries.filter { it.contentKey in shownKeys } }
    val move: SceneTransition = {
        val motion = current.value.motion
        val from = initialState.topRoute
        val to = targetState.topRoute

        ContentTransform(motion.shellEnter(from, to, axis), motion.shellExit(from, to, axis), sizeTransform = null)
    }

    StartedNavDisplay(shown, { stack.pop() }, SceneTransitions(move, move), Modifier.weight(1f))
}

/**
 * What the shell's destinations read when they compose: its navigation, what it hands its tabs, the motion, and the
 * shell's ViewModels, which the library shares with its tasks.
 */
private data class ShellGraphInputs(val navigation: ShellNavigation, val tabs: ShellTabs, val motion: NrMotion,
    val owner: ViewModelStoreOwner)

/** The library and its tasks share the shell's ViewModels, so opening another task preserves the selection. */
private fun EntryProviderScope<NavKey>.libraryTasks(stack: RouteStack, inputs: State<ShellGraphInputs>) {
    screen<LibraryTaskRoute>(stack) { nav ->
        val navigation = LibraryTaskNavigation(
            onBack = nav.back,
            onOpen = { task -> nav.navigate(LibraryTaskRoute(task)) },
        )

        CompositionLocalProvider(LocalViewModelStoreOwner provides inputs.value.owner) {
            LibraryTaskScreen(nav.route(), navigation)
        }
    }
}

private fun EntryProviderScope<NavKey>.tabDestinations(inputs: State<ShellGraphInputs>, stacks: TabStacks) {
    val stack = stacks.shown
    val open: (Any) -> Unit = { route -> inputs.value.navigation.onOpen(route) }
    val onOpenNovel: (Long) -> Unit = { novelId -> open(NovelDetailRoute(novelId)) }
    val openReader = { novel: Long, chapter: Long -> open(ReaderRoute(novel, chapter)) }
    val openExplore = { stacks.navigateToTab(TopLevelDestination.Explore) }

    screen<LibraryRoute>(stack) { nav ->
        val (_, tabs, motion, owner) = inputs.value

        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            motion.LibraryScreen(
                navigation = LibraryNavigation(
                    onOpenNovel = onOpenNovel,
                    onOpenChapter = openReader,
                    onOpenExplore = openExplore,
                    onTask = { route -> nav.move { pushSingleTop(route) } },
                    onMigrate = { ids -> open(MigrationConfigRoute(ids)) },
                    selection = tabs.selection(TopLevelDestination.Library),
                    scrollToTop = tabs.topRequest(TopLevelDestination.Library),
                    bell = tabs.bell,
                ),
                unreadNotifications = tabs.unread(),
            )
        }
    }

    entry<RecentsRoute> {
        val tabs = inputs.value.tabs

        RecentsScreen(RecentsNavigation(
            updates = UpdatesNavigation(onOpenNovel, openReader, tabs.selection(TopLevelDestination.Recents)),
            history = HistoryNavigation(openReader, onOpenNovel, openExplore, bell = tabs.bell),
            scrollToTop = tabs.topRequest(TopLevelDestination.Recents),
            bell = tabs.bell,
        ))
    }

    screen<ExploreRoute>(stack) { _ ->
        val tabs = inputs.value.tabs

        ExploreScreen(navigation = exploreNavigation(open).copy(
            scrollToTop = tabs.topRequest(TopLevelDestination.Explore), bell = tabs.bell))
    }

    // The tabs' holder lives as long as the shell, so the Fil's entry may keep the one it is built with.
    val feed = inputs.value.tabs
    feedDestinations(open) { routes ->
        routes.copy(bell = feed.bell, unreadMessages = feed.messages, scrollToTop = feed.topRequest(
            TopLevelDestination.Feed), bottomBar = feed.bottomBar)
    }

    entry<ProfileRoute> {
        val tabs = inputs.value.tabs

        ProfileScreen(navigation = profileNavigation(open).copy(scrollToTop = tabs.topRequest(
            TopLevelDestination.Profile), bell = tabs.bell))
    }
}

/**
 * What the shell hands its tabs: the counts, the requests to go to the top, the link of each tab's selection to the
 * bar, the bell and the unread messages, and the bottom bar the Fil slides away with its list.
 */
private data class ShellTabs(val unread: () -> Long, val topRequest: (TopLevelDestination) -> Flow<Unit>,
    val selection: (TopLevelDestination) -> TabSelection, val bell: () -> NotificationBellSpec?,
    val messages: () -> Long, val bottomBar: NrHidingBarState)

/** Shows the Fil when a screen over the shell asks for it, as a post published from La Forge does. */
@Composable
private fun FeedRequestEffect(navigation: ShellNavigation, stacks: TabStacks) {
    val requested by navigation.feedRequest.collectAsStateWithLifecycle()

    SideEffect(requested) {
        if (requested) {
            stacks.navigateToTab(TopLevelDestination.Feed)
            navigation.feedShown()
        }
    }
}

/** The bottom bar leaves while the keyboard is up, so a reply bar sits on the keyboard rather than above the bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun keyboardOpen(): Boolean = WindowInsets.isImeVisible

private fun NavKey.showsTabBar(selecting: Boolean): Boolean = when (this) {
    is LibraryRoute, is RecentsRoute -> !selecting
    else -> this !is LibraryTaskRoute
}
