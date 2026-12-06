package com.novelrealm.mobile.app.root

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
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
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.enter
import com.novelrealm.mobile.core.designsystem.motion.exit
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.navigation.EntryNavigator
import com.novelrealm.mobile.core.ui.navigation.RetainedLayers
import com.novelrealm.mobile.core.ui.navigation.RetainedScreens
import com.novelrealm.mobile.core.ui.navigation.isRoute
import com.novelrealm.mobile.core.ui.navigation.rememberRetainedScreens
import com.novelrealm.mobile.core.ui.navigation.retainedScreen
import com.novelrealm.mobile.core.ui.navigation.screen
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
                navController.currentDestination?.isRoute<ShellRoute>() == true) {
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
    val retained = rememberRetainedScreens(navController)

    Box(modifier.fillMaxSize()) {
        AppStatePanel(immersive = current?.destination?.isRoute<ReaderRoute>() == true) {
            Box(Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController, startDestination = ShellRoute, modifier = Modifier.fillMaxSize(),
                    enterTransition = { motion.enter(direction) }, exitTransition = { motion.exit(direction) },
                    popEnterTransition = { motion.enter(-direction) }, popExitTransition = { motion.exit(-direction) },
                ) {
                    retainedScreen<ShellRoute>(retained) { nav -> ShellEntry(nav, motion, send) }

                    preferenceDestinations(navController, onLogout)
                    settingsDestinations(navController, onLogout, appearance, sendTo)
                    memberDestinations(navController, send)
                    contentDestinations(navController, retained, appearance, sendTo)
                    messageDestinations(navController)
                }

                RetainedLayers(retained, Modifier.zIndex(-1f))
            }
        }

        SendToLayer(sending.value, navController) { sending.value = null }
    }
}

/** The tab shell, whose navigation is kept as long as its entry, so that its graph is never built again. */
@Composable
private fun ShellEntry(nav: EntryNavigator, motion: NrMotion, send: (SendItem) -> Unit) {
    val navigation = remember(nav) {
        ShellNavigation(onOpen = { nav.openOrSend(it, send) },
            feedRequest = nav.entry.savedStateHandle.getStateFlow(SHOW_FEED, false),
            feedShown = { nav.entry.savedStateHandle[SHOW_FEED] = false })
    }

    ShellScreen(motion = motion, navigation = navigation)
}

private fun NavGraphBuilder.settingsDestinations(navController: NavHostController, onLogout: () -> Unit,
    appearance: NrAppearance, sendTo: (MessageShareResponse) -> Unit) {
    screen<EditProfileRoute>(navController) { nav ->
        EditProfileScreen(navigation = EditProfileNavigation(nav.back, CustomizeNavigation(
            onShowcase = { memberId -> nav.navigate(ShowcaseRoute(memberId)) },
            onPinned = { nav.navigate(PinnedQuoteRoute) },
            onShelves = { enable -> nav.navigate(SharedShelvesRoute(enable)) },
            onPreview = { memberId -> nav.navigate(PublicProfileRoute(memberId, preview = true)) },
        )))
    }

    screen<PinnedQuoteRoute>(navController) { nav -> PinnedQuoteScreen(PinnedQuoteNavigation(nav.back)) }
    // The account no longer exists: the session is closed already, and the root switches to the sign-in on its own.
    screen<AccountRoute>(navController) { nav ->
        AccountScreen(navigation = AccountNavigation(onBack = nav.back, onAccountDeleted = nav.back,
            onLogout = onLogout, onEditProfile = { nav.navigate(EditProfileRoute) }))
    }

    screen<AppearanceRoute>(navController) { nav ->
        AppearanceScreen(AppearanceNavigation(nav.back), appearance = appearance)
    }

    screen<ReaderSettingsRoute>(navController) { nav -> ReaderSettingsScreen(ReaderSettingsNavigation(nav.back)) }
    composerDestinations(navController, appearance) { nav ->
        nav.move {
            getBackStackEntry<ShellRoute>().savedStateHandle[SHOW_FEED] = true
            popBackStack<ShellRoute>(inclusive = false)
        }
    }

    screen<GalleryRoute>(navController) { nav ->
        GalleryScreen(GalleryNavigation(nav.back, { source -> nav.navigate(ForgeRoute.from(source)) },
            { postId -> nav.navigate(PostRoute(postId)) }, { novelId ->
                nav.move {
                    popBackStack()
                    navigate(NovelDetailRoute(novelId))
                }
            }, sendTo))
    }

    inboxDestinations(navController)
}

private fun NavGraphBuilder.memberDestinations(navController: NavHostController, send: (SendItem) -> Unit) {
    screen<PostRoute>(navController) { nav ->
        val open: (Any) -> Unit = { nav.openOrSend(it, send) }
        val feed = feedNavigation(open) { open(it) }.printingCards()
        PostScreen(nav.entry.toRoute(), PostNavigation(feed, nav.back))
    }

    screen<PublicProfileRoute>(navController) { nav ->
        PublicProfileScreen(PublicProfileNavigation(profileNavigation({ nav.openOrSend(it, send) }, nav.back)))
    }

    screen<ReaderSearchRoute>(navController) { nav ->
        ReaderSearchScreen(ReaderSearchNavigation(nav.back, { id -> nav.navigate(PublicProfileRoute(id)) },
            { id -> nav.navigate(ConversationRoute(memberId = id)) },
            { id, pseudo -> nav.navigate(ReportMemberRoute(id, pseudo)) }))
    }

    screen<MemberListsRoute>(navController) { nav ->
        MemberListsScreen(nav.entry.toRoute(), MemberListsNavigation(nav.back,
            { nav.navigate(PublicProfileRoute(it)) }, { nav.navigate(ConversationRoute(memberId = it)) },
            { id, pseudo -> nav.navigate(ReportMemberRoute(id, pseudo)) }, { nav.openOrSend(it, send) },
            { nav.navigate(ReaderSearchRoute()) }))
    }

    screen<ShowcaseRoute>(navController) { nav -> ShowcaseScreen(ShowcaseNavigation(nav.back)) }
    screen<SharedShelfRoute>(navController) { nav ->
        SharedShelfScreen(nav.entry.toRoute(), SharedShelfNavigation(nav.back) { nav.navigate(NovelDetailRoute(it)) })
    }

    screen<ReportMemberRoute>(navController) { nav ->
        ReportMemberScreen(nav.entry.toRoute(), ReportMemberNavigation(nav.back))
    }
}

private fun NavGraphBuilder.contentDestinations(navController: NavHostController, retained: RetainedScreens,
    appearance: NrAppearance, sendTo: (MessageShareResponse) -> Unit) {
    retainedScreen<NovelDetailRoute>(retained) { nav ->
        NovelDetailScreen(
            navigation = NovelDetailNavigation(
                onBack = nav.back,
                onOpenReader = { novelId, chapterId, fromTop ->
                    nav.navigate(ReaderRoute(novelId, chapterId, fromTop = fromTop))
                },
                onOpenReviews = { id, caughtUp -> nav.navigate(ReviewsRoute(id, caughtUp = caughtUp)) },
                onSearch = { term, genreId -> nav.navigate(NovelLookupRoute(term, genreId)) },
                onSendTo = sendTo,
            ),
        )
    }

    screen<NovelLookupRoute>(navController) { nav ->
        val route = nav.entry.toRoute<NovelLookupRoute>()
        NovelLookupScreen(route, NovelLookupNavigation(nav.back) { id -> nav.navigate(NovelDetailRoute(id)) })
    }

    screen<ReviewsRoute>(navController) { nav ->
        val owner = remember(nav) { navController.previousBackStackEntry ?: nav.entry }
        ReviewDestination(nav.entry.toRoute(), owner, nav.back) { nav.navigate(PostRoute(it)) }
    }

    screen<ReaderRoute>(navController) { nav ->
        ReaderScreen(appearance = appearance,
            navigation = ReaderNavigation(
                onBack = nav.back,
                onCreateCard = { source -> nav.navigate(ForgeRoute.from(source)) },
                onOpenUser = { userId -> nav.navigate(PublicProfileRoute(userId)) },
                onSendTo = sendTo,
            ),
        )
    }
}

internal data class RootNavigation(val onLogout: () -> Unit, val pendingTarget: PushTarget?,
    val onOpenTarget: (PushTarget) -> Unit, val socialLink: String? = null, val consumeLink: () -> Unit = {})
