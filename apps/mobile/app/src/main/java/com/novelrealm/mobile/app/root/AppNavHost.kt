package com.novelrealm.mobile.app.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.app.shell.ShellNavigation
import com.novelrealm.mobile.app.shell.ShellRoute
import com.novelrealm.mobile.app.shell.ShellScreen
import com.novelrealm.mobile.feature.account.security.AccountNavigation
import com.novelrealm.mobile.feature.account.security.AccountRoute
import com.novelrealm.mobile.feature.account.security.AccountScreen
import com.novelrealm.mobile.feature.appearance.theme.AppearanceNavigation
import com.novelrealm.mobile.feature.appearance.theme.AppearanceRoute
import com.novelrealm.mobile.feature.appearance.theme.AppearanceScreen
import com.novelrealm.mobile.feature.inbox.overview.InboxNavigation
import com.novelrealm.mobile.feature.inbox.overview.InboxRoute
import com.novelrealm.mobile.feature.inbox.overview.InboxScreen
import com.novelrealm.mobile.feature.member.PublicProfileNavigation
import com.novelrealm.mobile.feature.member.PublicProfileRoute
import com.novelrealm.mobile.feature.member.PublicProfileScreen
import com.novelrealm.mobile.feature.novel.detail.NovelDetailNavigation
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.feature.novel.detail.NovelDetailScreen
import com.novelrealm.mobile.feature.profile.edit.EditProfileNavigation
import com.novelrealm.mobile.feature.profile.edit.EditProfileRoute
import com.novelrealm.mobile.feature.profile.edit.EditProfileScreen
import com.novelrealm.mobile.feature.quote.myquotes.MyQuotesNavigation
import com.novelrealm.mobile.feature.quote.myquotes.MyQuotesRoute
import com.novelrealm.mobile.feature.quote.myquotes.MyQuotesScreen
import com.novelrealm.mobile.feature.reader.chapter.ReaderNavigation
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderScreen
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsNavigation
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsRoute
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsScreen
import com.novelrealm.mobile.feature.review.overview.ReviewsNavigation
import com.novelrealm.mobile.feature.review.overview.ReviewsRoute
import com.novelrealm.mobile.feature.review.overview.ReviewsScreen

/**
 * The root navigation of the signed-in app: the tab shell at the base, and the screens that open full screen over it,
 * hiding the bottom bar. Each screen reaches another through its navigation callbacks, wired here. A tapped
 * notification opens its [pendingTarget] over the shell, so that going back leads to the app, then [onOpenTarget]
 * reports it opened.
 */
@Composable
fun AppNavHost(
    onLogout: () -> Unit,
    pendingTarget: PushTarget?,
    onOpenTarget: (PushTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val currentOnOpenTarget by rememberUpdatedState(onOpenTarget)

    LaunchedEffect(pendingTarget) {
        if (pendingTarget != null) {
            routeOf(pendingTarget)?.let { route -> navController.navigate(route) }
            currentOnOpenTarget(pendingTarget)
        }
    }

    NavHost(navController = navController, startDestination = ShellRoute, modifier = modifier) {
        composable<ShellRoute> {
            ShellScreen(
                navigation = ShellNavigation(onLogout = onLogout, onOpen = { route -> navController.navigate(route) }),
            )
        }

        settingsDestinations(navController)
        contentDestinations(navController)
    }
}

private fun NavGraphBuilder.settingsDestinations(navController: NavHostController) {
    val onBack: () -> Unit = { navController.popBackStack() }

    composable<EditProfileRoute> { EditProfileScreen(navigation = EditProfileNavigation(onBack = onBack)) }
    // The account no longer exists: the session is closed already, and the root switches to the sign-in on its own.
    composable<AccountRoute> {
        AccountScreen(navigation = AccountNavigation(onBack = onBack, onAccountDeleted = onBack))
    }

    composable<AppearanceRoute> { AppearanceScreen(navigation = AppearanceNavigation(onBack = onBack)) }
    composable<ReaderSettingsRoute> { ReaderSettingsScreen(navigation = ReaderSettingsNavigation(onBack = onBack)) }
    composable<MyQuotesRoute> {
        MyQuotesScreen(
            navigation = MyQuotesNavigation(
                onBack = onBack,
                onOpenPassage = { novelId, chapterId, block ->
                    navController.navigate(ReaderRoute(novelId, chapterId, block = block))
                },
            ),
        )
    }

    composable<InboxRoute> {
        InboxScreen(
            navigation = InboxNavigation(
                onBack = onBack,
                onOpenChapter = { novelId, chapterId, block, openComments ->
                    navController.navigate(ReaderRoute(novelId, chapterId, block, openComments))
                },
            ),
        )
    }
}

private fun NavGraphBuilder.contentDestinations(navController: NavHostController) {
    val onBack: () -> Unit = { navController.popBackStack() }

    composable<PublicProfileRoute> { entry ->
        PublicProfileScreen(route = entry.toRoute(), navigation = PublicProfileNavigation(onBack = onBack))
    }

    composable<NovelDetailRoute> {
        NovelDetailScreen(
            navigation = NovelDetailNavigation(
                onBack = onBack,
                onOpenReader = { novelId, chapterId -> navController.navigate(ReaderRoute(novelId, chapterId)) },
                onOpenReviews = { novelId -> navController.navigate(ReviewsRoute(novelId)) },
            ),
        )
    }

    composable<ReviewsRoute> { ReviewsScreen(navigation = ReviewsNavigation(onBack = onBack)) }
    composable<ReaderRoute> {
        ReaderScreen(
            navigation = ReaderNavigation(
                onBack = onBack,
                onOpenUser = { userId -> navController.navigate(PublicProfileRoute(userId)) },
            ),
        )
    }
}

/** The reader at the passage or the discussion of the notification, or the page of the novel; nothing once gone. */
private fun routeOf(target: PushTarget): Any? {
    val novelId = target.novelId
    val chapterId = target.chapterId
    val block = target.block

    return when {
        novelId == null -> null
        chapterId == null -> NovelDetailRoute(novelId)
        block != null -> ReaderRoute(novelId, chapterId, block = block)
        else -> ReaderRoute(novelId, chapterId, openComments = target.openComments)
    }
}
