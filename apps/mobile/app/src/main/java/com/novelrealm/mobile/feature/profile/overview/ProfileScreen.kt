package com.novelrealm.mobile.feature.profile.overview

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.AuthProviderType
import com.novelrealm.client.model.UserResponse
import com.novelrealm.client.model.UserStatsResponse
import com.novelrealm.mobile.core.data.preferences.AppPreferences
import com.novelrealm.mobile.core.designsystem.settings.SettingsDivider
import com.novelrealm.mobile.core.designsystem.settings.SettingsLabel
import com.novelrealm.mobile.core.designsystem.settings.SettingsRow
import com.novelrealm.mobile.core.designsystem.settings.SettingsRowOptions
import com.novelrealm.mobile.core.designsystem.settings.SettingsSection
import com.novelrealm.mobile.core.designsystem.theme.AccentPalette
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmWordmark
import com.novelrealm.mobile.core.ui.profilecard.ProfileBio
import com.novelrealm.mobile.core.ui.profilecard.ProfileChip
import com.novelrealm.mobile.core.ui.profilecard.ProfileHeader
import com.novelrealm.mobile.core.ui.profilecard.ProfileHero
import com.novelrealm.mobile.feature.profile.stats.ReadingStatsSection

private const val FOOTER_ALPHA = 0.6f

private val SECTION_GAP = 20.dp
private val FOOTER_GAP = 32.dp

/**
 * [unreadNotifications] is held by the shell, so that the same count marks the tab and the Activity row: a badge on the
 * tab with nowhere to go once here would be a dead end.
 */
@Composable
fun ProfileScreen(
    navigation: ProfileNavigation,
    unreadNotifications: Long,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.onAction(ProfileAction.Refresh) }

    ProfileContent(
        uiState = uiState,
        unreadNotifications = unreadNotifications,
        onAction = { action ->
            when (action) {
                ProfileAction.Refresh -> viewModel.onAction(action)
                ProfileAction.Logout -> navigation.onLogout()
                is ProfileAction.Open -> navigation.open(action.link, context)
            }
        },
        modifier = modifier,
    )
}

private fun ProfileNavigation.open(link: ProfileLink, context: Context) = when (link) {
    ProfileLink.EDIT_PROFILE -> onEditProfile()
    ProfileLink.ACCOUNT -> onOpenAccount()
    ProfileLink.MY_QUOTES -> onOpenMyQuotes()
    ProfileLink.ACTIVITY -> onOpenActivity()
    ProfileLink.APPEARANCE -> onOpenAppearance()
    ProfileLink.READER_SETTINGS -> onOpenReaderSettings()
    // Each kind of notification is a channel of Android, which the user turns on and off in its settings.
    ProfileLink.NOTIFICATIONS -> context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
}

@Composable
internal fun ProfileContent(
    uiState: ProfileUiState,
    unreadNotifications: Long,
    onAction: (ProfileAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmLogout by remember { mutableStateOf(false) }
    val user = uiState.user

    if (user == null) {
        AccountPlaceholder(error = uiState.error, onRetry = { onAction(ProfileAction.Refresh) }, modifier = modifier)
    } else {
        ProfileHub(
            content = ProfileHubContent(user, uiState.stats, uiState.preferences, unreadNotifications),
            onOpen = { onAction(ProfileAction.Open(it)) },
            onLogoutRequest = { confirmLogout = true },
            modifier = modifier,
        )
    }

    if (confirmLogout) {
        LogoutDialog(
            onConfirm = {
                confirmLogout = false
                onAction(ProfileAction.Logout)
            },
            onDismiss = { confirmLogout = false },
        )
    }
}

@Immutable
private data class ProfileHubContent(
    val user: UserResponse,
    val stats: UserStatsResponse?,
    val preferences: AppPreferences,
    val unreadNotifications: Long,
)

@Composable
private fun ProfileHub(
    content: ProfileHubContent,
    onOpen: (ProfileLink) -> Unit,
    onLogoutRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        OwnProfileHero(content.user)

        Spacer(Modifier.height(8.dp))
        content.stats?.let { stats ->
            ReadingStatsSection(stats)
            Spacer(Modifier.height(SECTION_GAP))
        }

        AccountSection(onOpen)

        Spacer(Modifier.height(SECTION_GAP))
        CollectionSection(unreadNotifications = content.unreadNotifications, onOpen = onOpen)

        Spacer(Modifier.height(SECTION_GAP))
        PersonalizationSection(preferences = content.preferences, onOpen = onOpen)

        Spacer(Modifier.height(SECTION_GAP))
        SessionSection(email = content.user.email.orEmpty(), onLogoutRequest = onLogoutRequest)

        ProfileFooter()
    }
}

@Composable
private fun OwnProfileHero(user: UserResponse) {
    ProfileHero(header = ProfileHeader(user.pseudo, user.bannerUrl, user.avatarUrl)) {
        Text(
            text = user.pseudo,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(2.dp))
        Text(
            text = user.email.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val bio = user.bio

        if (!bio.isNullOrBlank()) {
            ProfileBio(bio = bio, modifier = Modifier.padding(top = 12.dp))
        }

        Spacer(Modifier.height(12.dp))
        ProfileChip(text = if (user.provider == AuthProviderType.GOOGLE) "Compte Google" else "Compte NovelRealm")
    }
}

@Composable
private fun SessionSection(email: String, onLogoutRequest: () -> Unit) {
    SettingsSection(title = "Session") {
        SettingsRow(
            label = SettingsLabel(Icons.AutoMirrored.Filled.Logout, "Se déconnecter", email),
            onClick = onLogoutRequest,
            options = SettingsRowOptions(destructive = true, showChevron = false),
        )
    }
}

@Composable
private fun ProfileFooter() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(FOOTER_GAP))
        NovelRealmWordmark(style = MaterialTheme.typography.titleMedium)
        Text(
            text = "Application mobile",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = FOOTER_ALPHA),
        )

        Spacer(Modifier.height(FOOTER_GAP))
    }
}

@Composable
private fun AccountSection(onOpen: (ProfileLink) -> Unit) {
    SettingsSection(title = "Compte") {
        SettingsRow(
            label = SettingsLabel(Icons.Filled.Person, "Modifier le profil", "Pseudo, bio, photo et bannière"),
            onClick = { onOpen(ProfileLink.EDIT_PROFILE) },
        )

        SettingsDivider()
        SettingsRow(
            label = SettingsLabel(Icons.Filled.Lock, "Sécurité", "Mot de passe et suppression du compte"),
            onClick = { onOpen(ProfileLink.ACCOUNT) },
        )
    }
}

@Composable
private fun CollectionSection(unreadNotifications: Long, onOpen: (ProfileLink) -> Unit) {
    SettingsSection(title = "Ma collection") {
        SettingsRow(
            label = SettingsLabel(Icons.Filled.FormatQuote, "Mes citations", "Les passages que tu as gardés"),
            onClick = { onOpen(ProfileLink.MY_QUOTES) },
        )

        SettingsDivider()
        SettingsRow(
            label = SettingsLabel(
                icon = Icons.AutoMirrored.Filled.Chat,
                title = "Activité",
                subtitle = "Ce qu'on t'écrit, et tout ce que tu as écrit",
            ),
            onClick = { onOpen(ProfileLink.ACTIVITY) },
            options = SettingsRowOptions(badge = unreadNotifications),
        )
    }
}

@Composable
private fun PersonalizationSection(preferences: AppPreferences, onOpen: (ProfileLink) -> Unit) {
    val reader = preferences.reader

    SettingsSection(title = "Personnalisation") {
        SettingsRow(
            label = SettingsLabel(
                icon = Icons.Filled.Palette,
                title = "Apparence",
                subtitle = "${preferences.themeMode.label} · ${preferences.accent.label}",
            ),
            onClick = { onOpen(ProfileLink.APPEARANCE) },
            options = SettingsRowOptions(tint = AccentPalette.named(preferences.accent.id).base),
        )

        SettingsDivider()
        SettingsRow(
            label = SettingsLabel(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = "Préférences de lecture",
                subtitle = "${reader.fontSize} sp · ${reader.font.label} · ${reader.theme.label}",
            ),
            onClick = { onOpen(ProfileLink.READER_SETTINGS) },
        )

        SettingsDivider()
        SettingsRow(
            label = SettingsLabel(
                icon = Icons.Filled.Notifications,
                title = "Notifications",
                subtitle = "Réponses, réactions et nouveaux chapitres",
            ),
            onClick = { onOpen(ProfileLink.NOTIFICATIONS) },
        )
    }
}

@Composable
private fun LogoutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
        title = { Text("Se déconnecter ?") },
        text = { Text("Tu devras saisir à nouveau tes identifiants pour revenir.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Se déconnecter", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}
