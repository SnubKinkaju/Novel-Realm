package com.novelrealm.mobile.ui.profile

import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.data.local.AppPreferences
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.data.remote.dto.account.UserStatsDto
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.navigation.SettingsRoutes
import com.novelrealm.mobile.ui.placeholder.EmptyScreen
import com.novelrealm.mobile.ui.placeholder.LoadingScreen
import com.novelrealm.mobile.ui.profilecard.ProfileBio
import com.novelrealm.mobile.ui.profilecard.ProfileChip
import com.novelrealm.mobile.ui.profilecard.ProfileHeader
import com.novelrealm.mobile.ui.profilecard.ProfileHero
import com.novelrealm.mobile.ui.settings.SettingsDivider
import com.novelrealm.mobile.ui.settings.SettingsLabel
import com.novelrealm.mobile.ui.settings.SettingsRow
import com.novelrealm.mobile.ui.settings.SettingsRowOptions
import com.novelrealm.mobile.ui.settings.SettingsSection
import com.novelrealm.mobile.ui.theme.NovelRealmWordmark
import com.novelrealm.mobile.ui.theme.palette

private const val FOOTER_ALPHA = 0.6f

private val SECTION_GAP = 20.dp
private val FOOTER_GAP = 32.dp

/** [onOpenSettings] receives a route of `SettingsRoutes`. */
@Immutable
data class ProfileNavigation(
    val onLogout: () -> Unit,
    val onOpenSettings: (route: String) -> Unit,
)

/**
 * [unreadNotifications] is held by the shell, so that the same count marks the tab and the Activity row: a badge on the
 * tab with nowhere to go once here would be a dead end.
 */
@Composable
fun ProfileScreen(
    navigation: ProfileNavigation,
    unreadNotifications: Long,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel {
        ProfileViewModel(ServiceLocator.userRepository, ServiceLocator.preferencesStore)
    },
) {
    val state by viewModel.state.collectAsState()
    val preferences by viewModel.preferences.collectAsState()
    var confirmLogout by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refresh() }

    AccountContent(state = state, onRetry = viewModel::refresh, modifier = modifier) { user ->
        ProfileHub(
            content = ProfileHubContent(user, state.stats, preferences, unreadNotifications),
            onOpenSettings = navigation.onOpenSettings,
            onLogoutRequest = { confirmLogout = true },
        )
    }

    if (confirmLogout) {
        LogoutDialog(
            onConfirm = {
                confirmLogout = false
                navigation.onLogout()
            },
            onDismiss = { confirmLogout = false },
        )
    }
}

/** The account once loaded, a spinner while it loads, and why it failed with a retry: both profile screens show it. */
@Composable
internal fun AccountContent(
    state: ProfileUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (UserDto) -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        val user = state.user

        when {
            state.isLoading -> LoadingScreen()
            user == null -> EmptyScreen(
                message = state.error ?: "Profil indisponible.",
                actionLabel = "Réessayer",
                onAction = onRetry,
            )
            else -> content(user)
        }
    }
}

@Immutable
private data class ProfileHubContent(
    val user: UserDto,
    val stats: UserStatsDto?,
    val preferences: AppPreferences,
    val unreadNotifications: Long,
)

@Composable
private fun ProfileHub(content: ProfileHubContent, onOpenSettings: (String) -> Unit, onLogoutRequest: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        OwnProfileHero(content.user)

        Spacer(Modifier.height(8.dp))
        content.stats?.let { stats ->
            ReadingStats(stats)
            Spacer(Modifier.height(SECTION_GAP))
        }

        AccountSection(onOpenSettings)

        Spacer(Modifier.height(SECTION_GAP))
        CollectionSection(unreadNotifications = content.unreadNotifications, onOpenSettings = onOpenSettings)

        Spacer(Modifier.height(SECTION_GAP))
        PersonalizationSection(preferences = content.preferences, onOpenSettings = onOpenSettings)

        Spacer(Modifier.height(SECTION_GAP))
        SessionSection(email = content.user.email, onLogoutRequest = onLogoutRequest)

        ProfileFooter()
    }
}

@Composable
private fun OwnProfileHero(user: UserDto) {
    ProfileHero(header = ProfileHeader(user.pseudo, user.bannerUrl, user.avatarUrl)) {
        Text(
            text = user.pseudo,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(2.dp))
        Text(
            text = user.email,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!user.bio.isNullOrBlank()) {
            ProfileBio(bio = user.bio, modifier = Modifier.padding(top = 12.dp))
        }

        Spacer(Modifier.height(12.dp))
        ProfileChip(text = if (user.isGoogleAccount) "Compte Google" else "Compte NovelRealm")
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
private fun AccountSection(onOpenSettings: (String) -> Unit) {
    SettingsSection(title = "Compte") {
        SettingsRow(
            label = SettingsLabel(Icons.Filled.Person, "Modifier le profil", "Pseudo, bio, photo et bannière"),
            onClick = { onOpenSettings(SettingsRoutes.EDIT_PROFILE) },
        )

        SettingsDivider()
        SettingsRow(
            label = SettingsLabel(Icons.Filled.Lock, "Sécurité", "Mot de passe et suppression du compte"),
            onClick = { onOpenSettings(SettingsRoutes.ACCOUNT) },
        )
    }
}

@Composable
private fun CollectionSection(unreadNotifications: Long, onOpenSettings: (String) -> Unit) {
    SettingsSection(title = "Ma collection") {
        SettingsRow(
            label = SettingsLabel(Icons.Filled.FormatQuote, "Mes citations", "Les passages que tu as gardés"),
            onClick = { onOpenSettings(SettingsRoutes.MY_QUOTES) },
        )

        SettingsDivider()
        SettingsRow(
            label = SettingsLabel(
                icon = Icons.AutoMirrored.Filled.Chat,
                title = "Activité",
                subtitle = "Ce qu'on t'écrit, et tout ce que tu as écrit",
            ),
            onClick = { onOpenSettings(SettingsRoutes.ACTIVITY) },
            options = SettingsRowOptions(badge = unreadNotifications),
        )
    }
}

@Composable
private fun PersonalizationSection(preferences: AppPreferences, onOpenSettings: (String) -> Unit) {
    val reader = preferences.reader

    SettingsSection(title = "Personnalisation") {
        SettingsRow(
            label = SettingsLabel(
                icon = Icons.Filled.Palette,
                title = "Apparence",
                subtitle = "${preferences.themeMode.label} · ${preferences.accent.label}",
            ),
            onClick = { onOpenSettings(SettingsRoutes.APPEARANCE) },
            options = SettingsRowOptions(tint = preferences.accent.palette.base),
        )

        SettingsDivider()
        SettingsRow(
            label = SettingsLabel(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = "Préférences de lecture",
                subtitle = "${reader.fontSize} sp · ${reader.font.label} · ${reader.theme.label}",
            ),
            onClick = { onOpenSettings(SettingsRoutes.READER) },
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
