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
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.feature.settings.hub.SettingsNavigation.Page

/** The main list of the settings, each category with Mihon's summary of what it holds. */
internal val settingsDirectory = listOf(
    SettingsEntry(Page.Appearance, "Apparence", Icons.Rounded.Palette, "Thème, format de date"),
    SettingsEntry(Page.Library, "Bibliothèque", Icons.Rounded.CollectionsBookmark,
        "Affichage, étagère de destination, tri"),
    SettingsEntry(Page.Reader, "Lecteur", Icons.AutoMirrored.Rounded.ChromeReaderMode,
        "Fond, police, mise en page, discussions"),
    SettingsEntry(Page.Downloads, "Téléchargements", Icons.Rounded.Download,
        "Wi-Fi, suppression, téléchargement automatique"),
    SettingsEntry(Page.Account, "Compte", Icons.Rounded.PersonOutline, "Profil, mot de passe, session"),
    SettingsEntry(Page.Notifications, "Notifications", Icons.Rounded.Notifications,
        "Catégories, aperçu des messages"),
    SettingsEntry(Page.Storage, "Données et stockage", Icons.Rounded.Storage,
        "Utilisation du stockage, chapitres téléchargés"),
    SettingsEntry(Page.Privacy, "Sécurité et confidentialité", Icons.Rounded.Security,
        "Profil privé, visibilité, messages"),
    SettingsEntry(Page.Advanced, "Avancé", Icons.Rounded.Code, "Optimisation de la batterie"),
    SettingsEntry(Page.About, "À propos", Icons.Rounded.Info, "NovelRealm ${BuildConfig.VERSION_NAME}"),
)

internal fun settingsEntry(page: Page): SettingsEntry = settingsDirectory.first { it.page == page }
