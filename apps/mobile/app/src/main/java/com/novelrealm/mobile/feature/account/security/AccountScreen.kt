package com.novelrealm.mobile.feature.account.security

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.banner.InfoBanner
import com.novelrealm.mobile.core.designsystem.settings.IconTile
import com.novelrealm.mobile.core.designsystem.settings.SettingsScaffold
import com.novelrealm.mobile.core.designsystem.settings.SettingsSection
import com.novelrealm.mobile.core.designsystem.settings.SettingsTopBar
import com.novelrealm.mobile.feature.account.deletion.DangerZoneSection
import com.novelrealm.mobile.feature.account.deletion.DeleteAccountDialog

/**
 * The security of the account: the change of the password, and the deletion of the account. The server has no reset by
 * email yet, so the screen says so plainly rather than showing a button that would lead nowhere.
 */
@Composable
fun AccountScreen(
    navigation: AccountNavigation,
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel = viewModel(factory = AccountViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnAccountDeleted by rememberUpdatedState(navigation.onAccountDeleted)

    LaunchedEffect(uiState.accountDeleted) {
        if (uiState.accountDeleted) currentOnAccountDeleted()
    }

    AccountContent(
        uiState = uiState,
        onAction = { action ->
            if (action == AccountAction.Back) navigation.onBack() else viewModel.onAction(action)
        },
        modifier = modifier,
    )
}

@Composable
internal fun AccountContent(
    uiState: AccountUiState,
    onAction: (AccountAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDeleteDialog by remember { mutableStateOf(false) }

    SettingsScaffold(
        topBar = SettingsTopBar(title = "Sécurité", onBack = { onAction(AccountAction.Back) }),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(8.dp))

            if (uiState.isGoogleAccount) {
                InfoBanner(
                    "Ton compte utilise la connexion Google : le mot de passe se gère directement chez Google.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            } else {
                PasswordSection(
                    state = uiState,
                    onFormChange = { onAction(AccountAction.EditPasswordForm(it)) },
                    onSubmit = { onAction(AccountAction.ChangePassword) },
                )

                Spacer(Modifier.height(20.dp))
                ForgottenPasswordSection()
            }

            Spacer(Modifier.height(28.dp))
            DangerZoneSection(
                isDeleting = uiState.isDeleting,
                error = uiState.deleteError,
                onDeleteRequest = { showDeleteDialog = true },
            )

            Spacer(Modifier.height(32.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    if (showDeleteDialog) {
        DeleteAccountDialog(
            pseudo = uiState.pseudo,
            isDeleting = uiState.isDeleting,
            onConfirm = {
                showDeleteDialog = false
                onAction(AccountAction.DeleteAccount)
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@Composable
private fun ForgottenPasswordSection() {
    SettingsSection(title = "Mot de passe oublié") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            IconTile(icon = Icons.AutoMirrored.Filled.HelpOutline, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(16.dp))
            Text(
                text = "La réinitialisation par email n'est pas encore disponible. " +
                    "Si tu as perdu ton mot de passe, contacte l'équipe NovelRealm.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
