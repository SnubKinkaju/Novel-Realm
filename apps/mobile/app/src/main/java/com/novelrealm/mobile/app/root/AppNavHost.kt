package com.novelrealm.mobile.app.root

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.app.cardprinter.printingCards
import com.novelrealm.mobile.app.navigation.composer.composerDestinations
import com.novelrealm.mobile.app.navigation.inbox.inboxDestinations
import com.novelrealm.mobile.app.navigation.inbox.routeOf
import com.novelrealm.mobile.app.navigation.messages.messageDestinations
import com.novelrealm.mobile.app.navigation.settings.preferenceDestinations
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.app.sendto.SendToLayer
import com.novelrealm.mobile.app.sendto.openOrSend
import com.novelrealm.mobile.app.sendto.rememberSending
import com.novelrealm.mobile.app.shell.SHOW_FEED
import com.novelrealm.mobile.app.shell.ShellNavigation
import com.novelrealm.mobile.app.shell.ShellRoute
import com.novelrealm.mobile.app.shell.ShellScreen
import com.novelrealm.mobile.app.shell.feedNavigation
import com.novelrealm.mobile.app.shell.profileNavigation
import com.novelrealm.mobile.app.statebanner.AppStatePanel
import com.novelrealm.mobile.core.designsystem.motion.enter
import com.novelrealm.mobile.core.designsystem.motion.exit
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.sendto.SendItem
import com.novelrealm.mobile.feature.account.security.AccountNavigation
import com.novelrealm.mobile.feature.account.security.AccountRoute
import com.novelrealm.mobile.feature.account.security.AccountScreen
import com.novelrealm.mobile.feature.appearance.theme.AppearanceNavigation
import com.novelrealm.mobile.feature.appearance.theme.AppearanceRoute
import com.novelrealm.mobile.feature.appearance.theme.AppearanceScreen
import com.novelrealm.mobile.feature.explore.lookup.NovelLookupNavigation
import com.novelrealm.mobile.feature.explore.lookup.NovelLookupRoute
import com.novelrealm.mobile.feature.explore.lookup.NovelLookupScreen
import com.novelrealm.mobile.feature.inbox.overview.InboxRoute
import com.novelrealm.mobile.feature.member.lists.MemberListsNavigation
import com.novelrealm.mobile.feature.member.lists.MemberListsRoute
import com.novelrealm.mobile.feature.member.lists.MemberListsScreen
import com.novelrealm.mobile.feature.member.search.ReaderSearchNavigation
import com.novelrealm.mobile.feature.member.search.ReaderSearchRoute
import com.novelrealm.mobile.feature.member.search.ReaderSearchScreen
import com.novelrealm.mobile.feature.messages.conversation.ConversationRoute
import com.novelrealm.mobile.feature.novel.detail.NovelDetailNavigation
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.feature.novel.detail.NovelDetailScreen
import com.novelrealm.mobile.feature.profile.customize.CustomizeNavigation
import com.novelrealm.mobile.feature.profile.edit.EditProfileNavigation
import com.novelrealm.mobile.feature.profile.edit.EditProfileRoute
import com.novelrealm.mobile.feature.profile.edit.EditProfileScreen
import com.novelrealm.mobile.feature.profile.pinning.PinnedQuoteNavigation
import com.novelrealm.mobile.feature.profile.pinning.PinnedQuoteRoute
import com.novelrealm.mobile.feature.profile.pinning.PinnedQuoteScreen
import com.novelrealm.mobile.feature.profile.report.ReportMemberNavigation
import com.novelrealm.mobile.feature.profile.report.ReportMemberRoute
import com.novelrealm.mobile.feature.profile.report.ReportMemberScreen
import com.novelrealm.mobile.feature.profile.shelf.SharedShelfNavigation
import com.novelrealm.mobile.feature.profile.shelf.SharedShelfRoute
import com.novelrealm.mobile.feature.profile.shelf.SharedShelfScreen
import com.novelrealm.mobile.feature.profile.showcase.ShowcaseNavigation
import com.novelrealm.mobile.feature.profile.showcase.ShowcaseRoute
import com.novelrealm.mobile.feature.profile.showcase.ShowcaseScreen
import com.novelrealm.mobile.feature.profile.visit.PublicProfileNavigation
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute
import com.novelrealm.mobile.feature.profile.visit.PublicProfileScreen
import com.novelrealm.mobile.feature.quote.forge.ForgeRoute
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryNavigation
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryRoute
import com.novelrealm.mobile.feature.quote.gallery.viewer.GalleryScreen
import com.novelrealm.mobile.feature.reader.chapter.ReaderNavigation
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderScreen
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsNavigation
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsRoute
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsScreen
import com.novelrealm.mobile.feature.review.overview.ReviewsRoute
import com.novelrealm.mobile.feature.settings.privacy.SharedShelvesRoute
import com.novelrealm.mobile.feature.socialfeed.post.PostNavigation
import com.novelrealm.mobile.feature.socialfeed.post.PostRoute
import com.novelrealm.mobile.feature.socialfeed.post.PostScreen

@Composable
internal fun AppNavHost(navigation: RootNavigation, appearance: NrAppearance, modifier: Modifier = Modifier) {
    val motion = appearance.motion
    val pendingTarget = navigation.pendingTarget
    val socialLink = navigation.socialLink
    val onLogout = navigation.onLogout
    val navController = rememberNavController()
    val currentOnOpenTarget by rememberUpdatedState(navigation.onOpenTarget)
    val consumeLink by rememberUpdatedState(navigation.consumeLink)

    LaunchedEffect(socialLink) {
        socialLink?.let(::socialDestination)?.let { route ->
            navController.navigate(route) { launchSingleTop = true }
            consumeLink()
        }
    }

    LaunchedEffect(pendingTarget) {
        if (pendingTarget != null) {
            val route = routeOf(pendingTarget)

            if (pendingTarget.conversationId == null && route != InboxRoute &&
                navController.currentDestination?.hasRoute<ShellRoute>() == true) {
                navController.navigate(InboxRoute)
            }

            if (route == InboxRoute) navController.navigate(InboxRoute) { launchSingleTop = true }
            else navController.navigate(route)
            currentOnOpenTarget(pendingTarget)
        }
    }

    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val sending = rememberSending()
    val send: (SendItem) -> Unit = { sending.value = it }
    val sendTo: (MessageShareResponse) -> Unit = { send(SendItem.Share(it)) }

    val current by navController.currentBackStackEntryAsState()

    Box(modifier.fillMaxSize()) {
        AppStatePanel(immersive = current?.destination?.hasRoute<ReaderRoute>() == true) {
            NavHost(
                navController = navController, startDestination = ShellRoute, modifier = Modifier.fillMaxSize(),
                enterTransition = { motion.enter(direction) }, exitTransition = { motion.exit(direction) },
                popEnterTransition = { motion.enter(-direction) }, popExitTransition = { motion.exit(-direction) },
            ) {
                composable<ShellRoute> { entry ->
                    ShellScreen(
                        motion = motion,
                        navigation = ShellNavigation(onOpen = { navController.openOrSend(it, send) },
                            feedRequest = entry.savedStateHandle.getStateFlow(SHOW_FEED, false),
                            feedShown = { entry.savedStateHandle[SHOW_FEED] = false }),
                    )
                }

                preferenceDestinations(navController, onLogout)
                settingsDestinations(navController, onLogout, appearance, sendTo)
                memberDestinations(navController, send)
                contentDestinations(navController, appearance, sendTo)
                messageDestinations(navController)
            }
        }

        SendToLayer(sending.value, navController) { sending.value = null }
    }
}

private fun NavGraphBuilder.settingsDestinations(navController: NavHostController, onLogout: () -> Unit,
    appearance: NrAppearance, sendTo: (MessageShareResponse) -> Unit) {
    val onBack: () -> Unit = { navController.popBackStack() }

    composable<EditProfileRoute> {
        EditProfileScreen(navigation = EditProfileNavigation(onBack, CustomizeNavigation(
            onShowcase = { memberId -> navController.navigate(ShowcaseRoute(memberId)) },
            onPinned = { navController.navigate(PinnedQuoteRoute) },
            onShelves = { enable -> navController.navigate(SharedShelvesRoute(enable)) },
            onPreview = { memberId -> navController.navigate(PublicProfileRoute(memberId, preview = true)) },
        )))
    }

    composable<PinnedQuoteRoute> { PinnedQuoteScreen(PinnedQuoteNavigation(onBack)) }
    // The account no longer exists: the session is closed already, and the root switches to the sign-in on its own.
    composable<AccountRoute> {
        AccountScreen(navigation = AccountNavigation(onBack = onBack, onAccountDeleted = onBack, onLogout = onLogout,
            onEditProfile = { navController.navigate(EditProfileRoute) }))
    }

    composable<AppearanceRoute> {
        AppearanceScreen(AppearanceNavigation(onBack), appearance = appearance)
    }

    composable<ReaderSettingsRoute> {
        ReaderSettingsScreen(ReaderSettingsNavigation(onBack))
    }

    composerDestinations(navController, appearance) {
        navController.getBackStackEntry<ShellRoute>().savedStateHandle[SHOW_FEED] = true
        navController.popBackStack<ShellRoute>(inclusive = false)
    }

    composable<GalleryRoute> {
        GalleryScreen(GalleryNavigation(onBack, { source -> navController.navigate(ForgeRoute.from(source)) },
            { postId -> navController.navigate(PostRoute(postId)) }, { novelId ->
                navController.popBackStack()
                navController.navigate(NovelDetailRoute(novelId))
            }, sendTo))
    }

    inboxDestinations(navController)
}

private fun NavGraphBuilder.memberDestinations(navController: NavHostController, send: (SendItem) -> Unit) {
    val onBack: () -> Unit = { navController.popBackStack() }
    val open: (Any) -> Unit = { navController.openOrSend(it, send) }
    composable<PostRoute> { entry ->
        val route = entry.toRoute<PostRoute>()
        val feed = feedNavigation(open) { open(it) }.printingCards()
        PostScreen(route, PostNavigation(feed, onBack))
    }

    composable<PublicProfileRoute> {
        PublicProfileScreen(PublicProfileNavigation(profileNavigation(open, onBack)))
    }

    composable<ReaderSearchRoute> {
        ReaderSearchScreen(ReaderSearchNavigation(onBack, { id -> open(PublicProfileRoute(id)) },
            { id -> open(ConversationRoute(memberId = id)) }, { id, pseudo -> open(ReportMemberRoute(id, pseudo)) }))
    }

    composable<MemberListsRoute> { entry ->
        MemberListsScreen(entry.toRoute(), MemberListsNavigation(onBack, { open(PublicProfileRoute(it)) },
            { open(ConversationRoute(memberId = it)) }, { id, pseudo -> open(ReportMemberRoute(id, pseudo)) }, open,
            { open(ReaderSearchRoute()) }))
    }

    composable<ShowcaseRoute> { ShowcaseScreen(ShowcaseNavigation(onBack)) }
    composable<SharedShelfRoute> { entry ->
        SharedShelfScreen(entry.toRoute(), SharedShelfNavigation(onBack) { open(NovelDetailRoute(it)) })
    }

    composable<ReportMemberRoute> { entry ->
        ReportMemberScreen(entry.toRoute(), ReportMemberNavigation(onBack))
    }
}

private fun NavGraphBuilder.contentDestinations(navController: NavHostController, appearance: NrAppearance,
    sendTo: (MessageShareResponse) -> Unit) {
    val onBack: () -> Unit = { navController.popBackStack() }

    composable<NovelDetailRoute> {
        NovelDetailScreen(
            navigation = NovelDetailNavigation(
                onBack = onBack,
                onOpenReader = { novelId, chapterId, fromTop -> navController.navigate(ReaderRoute(novelId,
                    chapterId, fromTop = fromTop)) },
                onOpenReviews = { id, caughtUp -> navController.navigate(ReviewsRoute(id, caughtUp = caughtUp)) },
                onSearch = { term, genreId -> navController.navigate(NovelLookupRoute(term, genreId)) },
                onSendTo = sendTo,
            ),
        )
    }

    composable<NovelLookupRoute> { entry ->
        val route = entry.toRoute<NovelLookupRoute>()
        NovelLookupScreen(route, NovelLookupNavigation(onBack) { id -> navController.navigate(NovelDetailRoute(id)) })
    }

    composable<ReviewsRoute> { entry ->
        val owner = remember(entry) { navController.previousBackStackEntry ?: entry }
        ReviewDestination(entry.toRoute(), owner, onBack) { navController.navigate(PostRoute(it)) }
    }

    composable<ReaderRoute> {
        ReaderScreen(appearance = appearance,
            navigation = ReaderNavigation(
                onBack = onBack,
                onCreateCard = { source -> navController.navigate(ForgeRoute.from(source)) },
                onOpenUser = { userId -> navController.navigate(PublicProfileRoute(userId)) },
                onSendTo = sendTo,
            ),
        )
    }
}

internal data class RootNavigation(val onLogout: () -> Unit, val pendingTarget: PushTarget?,
    val onOpenTarget: (PushTarget) -> Unit, val socialLink: String? = null, val consumeLink: () -> Unit = {})
