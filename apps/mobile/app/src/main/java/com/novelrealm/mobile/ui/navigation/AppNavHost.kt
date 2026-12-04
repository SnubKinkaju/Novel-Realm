package com.novelrealm.mobile.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.novelrealm.mobile.ui.account.AccountScreen
import com.novelrealm.mobile.ui.appearance.AppearanceScreen
import com.novelrealm.mobile.ui.detail.novel.NovelDetailNavigation
import com.novelrealm.mobile.ui.detail.novel.NovelDetailScreen
import com.novelrealm.mobile.ui.inbox.InboxNavigation
import com.novelrealm.mobile.ui.inbox.InboxScreen
import com.novelrealm.mobile.ui.profile.EditProfileScreen
import com.novelrealm.mobile.ui.quotes.MyQuotesScreen
import com.novelrealm.mobile.ui.reader.appearance.ReaderSettingsScreen
import com.novelrealm.mobile.ui.reader.chapter.screen.ReaderNavigation
import com.novelrealm.mobile.ui.reader.chapter.screen.ReaderRoute
import com.novelrealm.mobile.ui.reader.chapter.screen.ReaderScreen
import com.novelrealm.mobile.ui.reviews.ReviewsScreen
import com.novelrealm.mobile.ui.social.PublicProfileScreen

/**
 * The root navigation of the signed-in app: the tab shell at the base, and the screens that open full screen over it,
 * hiding the bottom bar.
 */
@Composable
fun AppNavHost(onLogout: () -> Unit, modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = RootRoutes.MAIN, modifier = modifier) {
        composable(RootRoutes.MAIN) {
            MainScreen(navigation = shellNavigation(navController, onLogout))
        }
        settingsDestinations(navController)
        contentDestinations(navController)
        readerDestination(navController)
    }
}

private fun shellNavigation(navController: NavHostController, onLogout: () -> Unit) = ShellNavigation(
    onLogout = onLogout,
    onNovelClick = { novelId -> navController.navigate(RootRoutes.novel(novelId)) },
    onOpenReader = { novelId, chapterId -> navController.navigate(RootRoutes.reader(novelId, chapterId)) },
    onOpenSettings = { route -> navController.navigate(route) },
    onOpenNotifications = { navController.navigate(SettingsRoutes.ACTIVITY) },
)

private fun NavGraphBuilder.settingsDestinations(navController: NavHostController) {
    val onBack: () -> Unit = { navController.popBackStack() }

    composable(SettingsRoutes.EDIT_PROFILE) { EditProfileScreen(onBack = onBack) }
    // The account no longer exists: the session is closed already, and AppRoot switches to the sign-in on its own.
    composable(SettingsRoutes.ACCOUNT) { AccountScreen(onBack = onBack, onAccountDeletion = onBack) }
    composable(SettingsRoutes.APPEARANCE) { AppearanceScreen(onBack = onBack) }
    composable(SettingsRoutes.READER) { ReaderSettingsScreen(onBack = onBack) }
    composable(SettingsRoutes.MY_QUOTES) {
        MyQuotesScreen(
            onBack = onBack,
            onOpenPassage = { novelId, chapterId, block ->
                navController.navigate(RootRoutes.readerAt(novelId, chapterId, block))
            },
        )
    }
    composable(SettingsRoutes.ACTIVITY) {
        InboxScreen(
            navigation = InboxNavigation(
                onBack = onBack,
                onOpenChapter = { novelId, chapterId, block, comments ->
                    navController.navigate(RootRoutes.readerAt(novelId, chapterId, block, comments))
                },
            ),
        )
    }
}

private fun NavGraphBuilder.contentDestinations(navController: NavHostController) {
    val onBack: () -> Unit = { navController.popBackStack() }

    composable(RootRoutes.USER, arguments = listOf(longArgument(RootRoutes.ARGUMENT_USER))) { entry ->
        val userId = entry.arguments?.getLong(RootRoutes.ARGUMENT_USER) ?: return@composable
        PublicProfileScreen(userId = userId, onBack = onBack)
    }
    composable(RootRoutes.NOVEL, arguments = listOf(longArgument(RootRoutes.ARGUMENT_NOVEL))) { entry ->
        val novelId = entry.arguments?.getLong(RootRoutes.ARGUMENT_NOVEL) ?: return@composable
        NovelDetailScreen(
            novelId = novelId,
            navigation = NovelDetailNavigation(
                onBack = onBack,
                onOpenReader = { id, chapterId -> navController.navigate(RootRoutes.reader(id, chapterId)) },
                onOpenReviews = { id -> navController.navigate(RootRoutes.reviews(id)) },
            ),
        )
    }
    composable(RootRoutes.REVIEWS, arguments = listOf(longArgument(RootRoutes.ARGUMENT_NOVEL))) { entry ->
        val novelId = entry.arguments?.getLong(RootRoutes.ARGUMENT_NOVEL) ?: return@composable
        ReviewsScreen(novelId = novelId, onBack = onBack)
    }
}

private fun NavGraphBuilder.readerDestination(navController: NavHostController) {
    val arguments = listOf(
        longArgument(RootRoutes.ARGUMENT_NOVEL),
        longArgument(RootRoutes.ARGUMENT_CHAPTER),
        navArgument(RootRoutes.ARGUMENT_BLOCK) {
            type = NavType.IntType
            defaultValue = RootRoutes.NO_BLOCK
        },
        navArgument(RootRoutes.ARGUMENT_COMMENTS) {
            type = NavType.BoolType
            defaultValue = false
        },
    )

    composable(RootRoutes.READER, arguments = arguments) { entry ->
        val routeArguments = entry.arguments ?: return@composable
        ReaderScreen(
            route = ReaderRoute(
                novelId = routeArguments.getLong(RootRoutes.ARGUMENT_NOVEL),
                chapterId = routeArguments.getLong(RootRoutes.ARGUMENT_CHAPTER),
                highlightBlock = routeArguments.getInt(RootRoutes.ARGUMENT_BLOCK),
                openComments = routeArguments.getBoolean(RootRoutes.ARGUMENT_COMMENTS),
            ),
            navigation = ReaderNavigation(
                onBack = { navController.popBackStack() },
                onOpenUser = { userId -> navController.navigate(RootRoutes.user(userId)) },
            ),
        )
    }
}

private fun longArgument(name: String) = navArgument(name) { type = NavType.LongType }
