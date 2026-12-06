package com.novelrealm.mobile.app.navigation.settings

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.spacing.isTabletLayout
import com.novelrealm.mobile.core.ui.navigation.EntryNavigator
import com.novelrealm.mobile.core.ui.navigation.dialogScreen
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.core.ui.settings.PREFERENCE_PANE
import com.novelrealm.mobile.core.ui.settings.PREFERENCE_TARGET
import com.novelrealm.mobile.feature.account.security.AccountNavigation
import com.novelrealm.mobile.feature.account.security.AccountRoute
import com.novelrealm.mobile.feature.account.security.AccountScreen
import com.novelrealm.mobile.feature.appearance.theme.AppearanceNavigation
import com.novelrealm.mobile.feature.appearance.theme.AppearanceRoute
import com.novelrealm.mobile.feature.appearance.theme.AppearanceScreen
import com.novelrealm.mobile.feature.download.queue.DownloadQueueNavigation
import com.novelrealm.mobile.feature.download.queue.DownloadQueueRoute
import com.novelrealm.mobile.feature.download.queue.DownloadQueueScreen
import com.novelrealm.mobile.feature.messages.settings.messagePrivacyScreen
import com.novelrealm.mobile.feature.profile.edit.EditProfileRoute
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsNavigation
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsRoute
import com.novelrealm.mobile.feature.reader.settings.ReaderSettingsScreen
import com.novelrealm.mobile.feature.settings.about.AboutRoute
import com.novelrealm.mobile.feature.settings.about.AboutScreen
import com.novelrealm.mobile.feature.settings.about.LicenseTextNavigation
import com.novelrealm.mobile.feature.settings.about.LicenseTextRoute
import com.novelrealm.mobile.feature.settings.about.LicenseTextScreen
import com.novelrealm.mobile.feature.settings.about.LicensesRoute
import com.novelrealm.mobile.feature.settings.about.LicensesScreen
import com.novelrealm.mobile.feature.settings.advanced.AdvancedSettingsRoute
import com.novelrealm.mobile.feature.settings.advanced.AdvancedSettingsScreen
import com.novelrealm.mobile.feature.settings.blocked.BlockedMembersNavigation
import com.novelrealm.mobile.feature.settings.blocked.BlockedMembersRoute
import com.novelrealm.mobile.feature.settings.blocked.BlockedMembersScreen
import com.novelrealm.mobile.feature.settings.downloads.DownloadSettingsRoute
import com.novelrealm.mobile.feature.settings.downloads.DownloadSettingsScreen
import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation
import com.novelrealm.mobile.feature.settings.hub.SettingsRoute
import com.novelrealm.mobile.feature.settings.hub.SettingsScreen
import com.novelrealm.mobile.feature.settings.library.LibrarySettingsRoute
import com.novelrealm.mobile.feature.settings.library.LibrarySettingsScreen
import com.novelrealm.mobile.feature.settings.notifications.NotificationSettingsRoute
import com.novelrealm.mobile.feature.settings.notifications.NotificationSettingsScreen
import com.novelrealm.mobile.feature.settings.privacy.PrivacyNavigation
import com.novelrealm.mobile.feature.settings.privacy.PrivacyRoute
import com.novelrealm.mobile.feature.settings.privacy.PrivacyScreen
import com.novelrealm.mobile.feature.settings.privacy.SharedShelvesNavigation
import com.novelrealm.mobile.feature.settings.privacy.SharedShelvesRoute
import com.novelrealm.mobile.feature.settings.privacy.SharedShelvesScreen
import com.novelrealm.mobile.feature.settings.search.SettingsSearchNavigation
import com.novelrealm.mobile.feature.settings.search.SettingsSearchRoute
import com.novelrealm.mobile.feature.settings.search.SettingsSearchScreen
import com.novelrealm.mobile.feature.settings.storage.StorageSettingsRoute
import com.novelrealm.mobile.feature.settings.storage.StorageSettingsScreen

/** Who may write to the member, which the messages own and the privacy settings show under the profile. */
private val privacyMessages: @Composable (Boolean?) -> List<Preference> = { listOf(messagePrivacyScreen(it)) }

/** The settings, Mihon's way: the list of categories, its search, and the category screens, which the root opens. */
internal fun NavGraphBuilder.preferenceDestinations(controller: NavHostController, onLogout: () -> Unit) {
    screen<SettingsRoute>(controller) { nav ->
        val navigation = SettingsNavigation(nav.back, { page -> nav.navigate(page.route()) },
            { nav.navigate(SettingsSearchRoute) }, { nav.navigate(DownloadQueueRoute) })

        SettingsScreen(navigation) { page -> SettingsPane(page, nav, onLogout) }
    }

    screen<SettingsSearchRoute>(controller) { nav ->
        val twoPane = isTabletLayout()
        val navigation = SettingsSearchNavigation(nav.back) { page, key -> nav.openFound(page, key, twoPane) }

        SettingsSearchScreen(navigation) { page -> settingsPreferences(page) }
    }

    screen<PrivacyRoute>(controller) { nav ->
        PrivacyScreen(nav.privacyNavigation(nav.back), messages = privacyMessages)
    }

    dialogScreen<SharedShelvesRoute>(controller) { nav ->
        SharedShelvesScreen(nav.entry.toRoute(), SharedShelvesNavigation(nav.back))
    }

    screen<BlockedMembersRoute>(controller) { nav ->
        BlockedMembersScreen(BlockedMembersNavigation(nav.back) { id -> nav.navigate(PublicProfileRoute(id)) })
    }

    screen<LibrarySettingsRoute>(controller) { nav -> LibrarySettingsScreen(nav.back) }
    screen<NotificationSettingsRoute>(controller) { nav -> NotificationSettingsScreen(nav.back) }
    screen<DownloadSettingsRoute>(controller) { nav -> DownloadSettingsScreen(nav.back) }
    screen<StorageSettingsRoute>(controller) { nav -> StorageSettingsScreen(nav.back) }
    screen<AdvancedSettingsRoute>(controller) { nav -> AdvancedSettingsScreen(nav.back) }
    screen<DownloadQueueRoute>(controller) { nav ->
        DownloadQueueScreen(DownloadQueueNavigation(nav.back) { nav.navigate(DownloadSettingsRoute) })
    }

    screen<AboutRoute>(controller) { nav -> AboutScreen(nav.back, { nav.navigate(LicensesRoute) }) }
    screen<LicensesRoute>(controller) { nav ->
        LicensesScreen(nav.back, { entry -> nav.navigate(LicenseTextRoute(entry)) })
    }

    screen<LicenseTextRoute>(controller) { nav ->
        LicenseTextScreen(nav.entry.toRoute(), LicenseTextNavigation(nav.back))
    }
}

/** A category beside the list on a tablet: Mihon shows it without a way back, the list being there. */
@Composable
private fun SettingsPane(page: SettingsNavigation.Page, nav: EntryNavigator, onLogout: () -> Unit) {
    when (page) {
        SettingsNavigation.Page.Appearance -> AppearanceScreen(AppearanceNavigation(null))
        SettingsNavigation.Page.Library -> LibrarySettingsScreen(null)
        SettingsNavigation.Page.Reader -> ReaderSettingsScreen(ReaderSettingsNavigation(null))
        SettingsNavigation.Page.Downloads -> DownloadSettingsScreen(null)
        SettingsNavigation.Page.Account -> AccountScreen(AccountNavigation(null, nav.back, onLogout,
            { nav.navigate(EditProfileRoute) }))
        SettingsNavigation.Page.Notifications -> NotificationSettingsScreen(null)
        SettingsNavigation.Page.Storage -> StorageSettingsScreen(null)
        SettingsNavigation.Page.Privacy -> PrivacyScreen(nav.privacyNavigation(null), messages = privacyMessages)
        SettingsNavigation.Page.Advanced -> AdvancedSettingsScreen(null)
        SettingsNavigation.Page.About -> AboutScreen(null, { nav.navigate(LicensesRoute) })
    }
}

private fun EntryNavigator.privacyNavigation(back: (() -> Unit)?) = PrivacyNavigation(back,
    { id -> navigate(PublicProfileRoute(id, preview = true)) }, { navigate(EditProfileRoute) },
    { navigate(BlockedMembersRoute) })

/**
 * Opens the category of a setting the search found, in place of the search, and has it brought in view. On a tablet
 * the list of the settings is under the search and shows the category beside it.
 */
private fun EntryNavigator.openFound(page: SettingsNavigation.Page, key: String, twoPane: Boolean) = move {
    if (twoPane) {
        popBackStack()
        currentBackStackEntry?.savedStateHandle?.set(PREFERENCE_PANE, page.name)
    } else {
        navigate(page.route()) { popUpTo<SettingsSearchRoute> { inclusive = true } }
    }

    currentBackStackEntry?.savedStateHandle?.set(PREFERENCE_TARGET, key)
}

private fun SettingsNavigation.Page.route(): Any = when (this) {
    SettingsNavigation.Page.Appearance -> AppearanceRoute
    SettingsNavigation.Page.Library -> LibrarySettingsRoute
    SettingsNavigation.Page.Reader -> ReaderSettingsRoute
    SettingsNavigation.Page.Downloads -> DownloadSettingsRoute
    SettingsNavigation.Page.Account -> AccountRoute
    SettingsNavigation.Page.Notifications -> NotificationSettingsRoute
    SettingsNavigation.Page.Storage -> StorageSettingsRoute
    SettingsNavigation.Page.Privacy -> PrivacyRoute
    SettingsNavigation.Page.Advanced -> AdvancedSettingsRoute
    SettingsNavigation.Page.About -> AboutRoute
}
