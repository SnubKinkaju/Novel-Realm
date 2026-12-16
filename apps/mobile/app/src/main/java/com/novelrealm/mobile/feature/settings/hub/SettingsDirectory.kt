// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.hub

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation.Page

/**
 * The main list of the settings, each category with Mihon's summary of what it holds; About has none, its row showing
 * the name and the version of the app as Mihon's does.
 */
internal val settingsDirectory = listOf(
    SettingsEntry(Page.Appearance, R.string.settings_appearance_title, Icons.Rounded.Palette,
        R.string.settings_appearance_summary),
    SettingsEntry(Page.Library, R.string.settings_library_title, Icons.Rounded.CollectionsBookmark,
        R.string.settings_library_summary),
    SettingsEntry(Page.Reader, R.string.settings_reader_title, Icons.AutoMirrored.Rounded.ChromeReaderMode,
        R.string.settings_reader_summary),
    SettingsEntry(Page.Downloads, R.string.settings_downloads_title, Icons.Rounded.Download,
        R.string.settings_downloads_summary),
    SettingsEntry(Page.Account, R.string.settings_account_title, Icons.Rounded.PersonOutline,
        R.string.settings_account_summary),
    SettingsEntry(Page.Notifications, R.string.settings_notifications_title, Icons.Rounded.Notifications,
        R.string.settings_notifications_summary),
    SettingsEntry(Page.Storage, R.string.settings_storage_title, Icons.Rounded.Storage,
        R.string.settings_storage_summary),
    SettingsEntry(Page.Privacy, R.string.settings_privacy_title, Icons.Rounded.Security,
        R.string.settings_privacy_summary),
    SettingsEntry(Page.Advanced, R.string.settings_advanced_title, Icons.Rounded.Code,
        R.string.settings_advanced_summary),
    SettingsEntry(Page.About, R.string.settings_about_title, Icons.Rounded.Info, null),
)

internal fun settingsEntry(page: Page): SettingsEntry = settingsDirectory.first { it.page == page }
