package com.novelrealm.mobile.app.root

import androidx.compose.animation.ContentTransform
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.app.cardprinter.printingCards
import com.novelrealm.mobile.app.navigation.composer.composerDestinations
import com.novelrealm.mobile.app.navigation.inbox.inboxDestinations
import com.novelrealm.mobile.app.navigation.inbox.routeOf
import com.novelrealm.mobile.app.navigation.messages.messageDestinations
import com.novelrealm.mobile.app.navigation.settings.preferenceDestinations
import com.novelrealm.mobile.app.navigation.explore.exploreDestinations
import com.novelrealm.mobile.app.navigation.explore.handover
import com.novelrealm.mobile.app.navigation.explore.migrationDestinations
import com.novelrealm.mobile.app.navigation.explore.searchGenre
import com.novelrealm.mobile.app.navigation.webview.webViewDestinations
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.app.notice.RootNoticeLayer
import com.novelrealm.mobile.app.notice.rememberRootNotice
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
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.backstack.rememberRouteEntries
import com.novelrealm.mobile.core.ui.backstack.rememberRouteStack
import com.novelrealm.mobile.core.ui.navigation.EntryNavigator
import com.novelrealm.mobile.core.ui.navigation.RetainedDisplay
import com.novelrealm.mobile.core.ui.navigation.SceneTransitions
import com.novelrealm.mobile.core.ui.navigation.topRoute
import com.novelrealm.mobile.core.ui.navigation.asRoute
import com.novelrealm.mobile.core.ui.navigation.retainedScreen
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.core.ui.sendto.SendItem
import com.novelrealm.mobile.feature.account.security.AccountNavigation
import com.novelrealm.mobile.feature.account.security.AccountRoute
import com.novelrealm.mobile.feature.account.security.AccountScreen
import com.novelrealm.mobile.feature.appearance.language.AppLanguageNavigation
import com.novelrealm.mobile.feature.appearance.language.AppLanguageRoute
import com.novelrealm.mobile.feature.appearance.language.AppLanguageScreen
import com.novelrealm.mobile.feature.appearance.theme.AppearanceNavigation
import com.novelrealm.mobile.feature.appearance.theme.AppearanceRoute
import com.novelrealm.mobile.feature.appearance.theme.AppearanceScreen
import com.novelrealm.mobile.feature.explore.lookup.NovelLookupNavigation
import com.novelrealm.mobile.feature.explore.lookup.NovelLookupRoute
import com.novelrealm.mobile.feature.explore.lookup.NovelLookupScreen
import com.novelrealm.mobile.feature.explore.migrationconfig.MigrationConfigRoute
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
import com.novelrealm.mobile.feature.webview.page.WebViewRoute

@Composable
internal fun AppNavHost(navigation: RootNavigation, appearance: NrAppearance, modifier: Modifier = Modifier) {
    val pendingTarget = navigation.pendingTarget
    val socialLink = navigation.socialLink
    val stack = rememberRouteStack(ShellRoute)
    val currentOnOpenTarget by rememberUpdatedState(navigation.onOpenTarget)
    val consumeLink by rememberUpdatedState(navigation.consumeLink)

    SideEffect(socialLink) {
        socialLink?.let(::socialDestination)?.let { route ->
            stack.pushSingleTop(route.asRoute())
            consumeLink()
        }
    }

    SideEffect(pendingTarget) {
        if (pendingTarget != null) {
            val route = routeOf(pendingTarget).asRoute()

            if (pendingTarget.conversationId == null && route != InboxRoute && stack.top is ShellRoute) {
                stack.push(InboxRoute)
            }

            if (route == InboxRoute) stack.pushSingleTop(InboxRoute) else stack.push(route)
            currentOnOpenTarget(pendingTarget)
        }
    }

    val sending = rememberSending()
    val send: (SendItem) -> Unit = { sending.value = it }
    val sendTo: (MessageShareResponse) -> Unit = { send(SendItem.Share(it)) }
    val notice = rememberRootNotice()
    val inputs = RootInputs(navigation.onLogout, appearance, send, sendTo) { notice.value = it }

    Box(modifier.fillMaxSize()) {
        AppStatePanel(immersive = stack.top is ReaderRoute) { RootDisplay(stack, inputs) }

        SendToLayer(sending.value, stack) { sending.value = null }
        RootNoticeLayer(notice.value, stack) { notice.value = null }
    }
}

/**
 * What the root's destinations read when they compose; they are built once per back stack. [notify] shows a notice
 * that outlives the screen asking for it.
 */
private data class RootInputs(val onLogout: () -> Unit, val appearance: NrAppearance, val send: (SendItem) -> Unit,
    val sendTo: (MessageShareResponse) -> Unit, val notify: (String) -> Unit)

/** The root's back stack: a screen opens over the previous one, which slides away, and back slides it in again. */
@Composable
private fun RootDisplay(stack: RouteStack, inputs: RootInputs) {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val current = rememberUpdatedState(inputs)
    val provider = remember(stack) { entryProvider<NavKey> { rootDestinations(stack, current) } }
    val entries = rememberRouteEntries(stack.places, stack.entries, provider)
    val transitions = remember(direction) {
        SceneTransitions(push = {
            val motion = current.value.appearance.motion

            motion.handover(initialState.topRoute, targetState.topRoute) ?: motion.slide(direction)
        }, pop = { current.value.appearance.motion.slide(-direction) })
    }

    RetainedDisplay(entries, onBack = { stack.pop() }, transitions = transitions)
}

/** A screen comes in from the side of [direction] and pushes the one it covers to the other side. */
private fun NrMotion.slide(direction: Int) = ContentTransform(enter(direction), exit(direction), sizeTransform = null)

private fun EntryProviderScope<NavKey>.rootDestinations(stack: RouteStack, inputs: State<RootInputs>) {
    val onLogout = { inputs.value.onLogout() }
    val send: (SendItem) -> Unit = { inputs.value.send(it) }
    val sendTo: (MessageShareResponse) -> Unit = { inputs.value.sendTo(it) }

    retainedScreen<ShellRoute>(stack) { nav -> ShellEntry(nav, inputs.value.appearance.motion, send) }

    preferenceDestinations(stack, onLogout)
    settingsDestinations(stack, onLogout, inputs, sendTo)
    memberDestinations(stack, send)
    contentDestinations(stack, inputs, sendTo)
    messageDestinations(stack)
    exploreDestinations(stack)
    migrationDestinations(stack)
    webViewDestinations(stack)
}

/** The tab shell, whose navigation is kept as long as its entry, so that its back stacks are never built again. */
@Composable
private fun ShellEntry(nav: EntryNavigator, motion: NrMotion, send: (SendItem) -> Unit) {
    val navigation = remember(nav) {
        ShellNavigation(onOpen = { nav.openOrSend(it, send) },
            feedRequest = nav.handle.getStateFlow(SHOW_FEED, false),
            feedShown = { nav.handle[SHOW_FEED] = false })
    }

    ShellScreen(motion = motion, navigation = navigation)
}

private fun EntryProviderScope<NavKey>.settingsDestinations(stack: RouteStack, onLogout: () -> Unit,
    inputs: State<RootInputs>, sendTo: (MessageShareResponse) -> Unit) {
    screen<EditProfileRoute>(stack) { nav ->
        EditProfileScreen(navigation = EditProfileNavigation(nav.back, CustomizeNavigation(
            onShowcase = { memberId -> nav.navigate(ShowcaseRoute(memberId)) },
            onPinned = { nav.navigate(PinnedQuoteRoute) },
            onShelves = { enable -> nav.navigate(SharedShelvesRoute(enable)) },
            onPreview = { memberId -> nav.navigate(PublicProfileRoute(memberId, preview = true)) },
        )))
    }

    screen<PinnedQuoteRoute>(stack) { nav -> PinnedQuoteScreen(PinnedQuoteNavigation(nav.back)) }
    // The account no longer exists: the session is closed already, and the root switches to the sign-in on its own.
    screen<AccountRoute>(stack) { nav ->
        AccountScreen(navigation = AccountNavigation(onBack = nav.back, onAccountDeleted = nav.back,
            onLogout = onLogout, onEditProfile = { nav.navigate(EditProfileRoute) }))
    }

    screen<AppearanceRoute>(stack) { nav ->
        AppearanceScreen(AppearanceNavigation(nav.back) { nav.navigate(AppLanguageRoute) },
            appearance = inputs.value.appearance)
    }

    screen<AppLanguageRoute>(stack) { nav -> AppLanguageScreen(AppLanguageNavigation(nav.back)) }

    screen<ReaderSettingsRoute>(stack) { nav -> ReaderSettingsScreen(ReaderSettingsNavigation(nav.back)) }
    composerDestinations(stack, { inputs.value.appearance }, { inputs.value.notify(it) }) { nav ->
        nav.move {
            handleOf(0)[SHOW_FEED] = true
            popTo(ShellRoute::class)
        }
    }

    screen<GalleryRoute>(stack) { nav ->
        GalleryScreen(GalleryNavigation(nav.back, { source -> nav.navigate(ForgeRoute.from(source)) },
            { postId -> nav.navigate(PostRoute(postId)) }, { novelId ->
                nav.move {
                    pop()
                    push(NovelDetailRoute(novelId))
                }
            }, sendTo))
    }

    inboxDestinations(stack)
}

private fun EntryProviderScope<NavKey>.memberDestinations(stack: RouteStack, send: (SendItem) -> Unit) {
    screen<PostRoute>(stack) { nav ->
        val open: (Any) -> Unit = { nav.openOrSend(it, send) }
        val feed = feedNavigation(open) { open(it) }.printingCards()
        PostScreen(nav.route(), PostNavigation(feed, nav.back))
    }

    screen<PublicProfileRoute>(stack) { nav ->
        PublicProfileScreen(PublicProfileNavigation(profileNavigation({ nav.openOrSend(it, send) }, nav.back)))
    }

    screen<ReaderSearchRoute>(stack) { nav ->
        ReaderSearchScreen(ReaderSearchNavigation(nav.back, { id -> nav.navigate(PublicProfileRoute(id)) },
            { id -> nav.navigate(ConversationRoute(memberId = id)) },
            { id, pseudo -> nav.navigate(ReportMemberRoute(id, pseudo)) }))
    }

    screen<MemberListsRoute>(stack) { nav ->
        MemberListsScreen(nav.route(), MemberListsNavigation(nav.back,
            { nav.navigate(PublicProfileRoute(it)) }, { nav.navigate(ConversationRoute(memberId = it)) },
            { id, pseudo -> nav.navigate(ReportMemberRoute(id, pseudo)) }, { nav.openOrSend(it, send) },
            { nav.navigate(ReaderSearchRoute()) }))
    }

    screen<ShowcaseRoute>(stack) { nav -> ShowcaseScreen(ShowcaseNavigation(nav.back)) }
    screen<SharedShelfRoute>(stack) { nav ->
        SharedShelfScreen(nav.route(), SharedShelfNavigation(nav.back) { nav.navigate(NovelDetailRoute(it)) })
    }

    screen<ReportMemberRoute>(stack) { nav ->
        ReportMemberScreen(nav.route(), ReportMemberNavigation(nav.back))
    }
}

private fun EntryProviderScope<NavKey>.contentDestinations(stack: RouteStack, inputs: State<RootInputs>,
    sendTo: (MessageShareResponse) -> Unit) {
    retainedScreen<NovelDetailRoute>(stack) { nav ->
        NovelDetailScreen(
            navigation = NovelDetailNavigation(
                onBack = nav.back,
                onOpenReader = { novelId, chapterId, fromTop ->
                    nav.navigate(ReaderRoute(novelId, chapterId, fromTop = fromTop))
                },
                onOpenReviews = { id, caughtUp -> nav.navigate(ReviewsRoute(id, caughtUp = caughtUp)) },
                onSearch = { term, genreId -> nav.navigate(NovelLookupRoute(term, genreId)) },
                onSendTo = sendTo,
                onMigrate = { id -> nav.navigate(MigrationConfigRoute(listOf(id))) },
                onSourceGenre = { sourceId, genre -> nav.move { searchGenre(sourceId, genre) } },
                onOpenWebView = { url, title -> nav.navigate(WebViewRoute(url, title)) },
                opening = nav.route<NovelDetailRoute>().request,
            ),
        )
    }

    screen<NovelLookupRoute>(stack) { nav ->
        val route = nav.route<NovelLookupRoute>()
        NovelLookupScreen(route, NovelLookupNavigation(nav.back) { id -> nav.navigate(NovelDetailRoute(id)) })
    }

    screen<ReviewsRoute>(stack) { nav ->
        // The reviews share the ViewModels of the novel under them, which stays composed.
        val depth = stack.routes.lastIndexOf(nav.key)
        val entryOwner = checkNotNull(LocalViewModelStoreOwner.current) { "The reviews have no ViewModels" }
        val owner = remember(nav) { stack.ownerOf(depth - 1) ?: entryOwner }
        ReviewDestination(nav.route(), owner, nav.back) { nav.navigate(PostRoute(it)) }
    }

    screen<ReaderRoute>(stack) { nav ->
        ReaderScreen(appearance = inputs.value.appearance,
            navigation = ReaderNavigation(
                onBack = nav.back,
                onCreateCard = { source -> nav.navigate(ForgeRoute.from(source)) },
                onOpenUser = { userId -> nav.navigate(PublicProfileRoute(userId)) },
                onSendTo = sendTo,
                onOpenWebView = { url -> nav.navigate(WebViewRoute(url)) },
            ),
        )
    }
}

internal data class RootNavigation(val onLogout: () -> Unit, val pendingTarget: PushTarget?,
    val onOpenTarget: (PushTarget) -> Unit, val socialLink: String? = null, val consumeLink: () -> Unit = {})
