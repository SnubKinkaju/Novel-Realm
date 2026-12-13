package com.novelrealm.mobile.app.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.text.resolve
import java.io.File
import com.novelrealm.mobile.R

private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

/** The authority of the FileProvider of the manifest, which hands the downloaded APK to the installer. */
private const val UPDATES_AUTHORITY_SUFFIX = ".updates"

/**
 * The update prompt over the whole app, sign-in screens included: an app too old for the server must still learn
 * that it has to update. Nothing shows while the app is up to date.
 */
@Composable
fun AppUpdatePanel(
    modifier: Modifier = Modifier,
    viewModel: AppUpdateViewModel = viewModel(factory = AppUpdateViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val pendingInstall = uiState.pendingInstall

    SideEffect(pendingInstall) {
        if (pendingInstall != null) {
            openInstaller(context, File(pendingInstall))
            viewModel.onAction(AppUpdateAction.InstallerOpened)
        }
    }

    val offer = uiState.offer ?: return

    AppUpdateDialog(offer = offer, download = uiState.download, onAction = viewModel::onAction, modifier = modifier)
}

@Composable
private fun AppUpdateDialog(
    offer: UpdateOffer,
    download: UpdateDownload,
    onAction: (AppUpdateAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val canPutOff = !offer.required && download !is UpdateDownload.Running

    AlertDialog(
        onDismissRequest = { if (canPutOff) onAction(AppUpdateAction.Dismiss) },
        properties = DialogProperties(dismissOnBackPress = canPutOff, dismissOnClickOutside = canPutOff),
        modifier = modifier,
        icon = { Icon(Icons.Filled.SystemUpdate, contentDescription = null) },
        title = { Text(stringResource(if (offer.required) R.string.app_update_required_title
            else R.string.app_update_available_title)) },
        text = { AppUpdateMessage(offer = offer, download = download) },
        confirmButton = {
            when (download) {
                UpdateDownload.Idle -> TextButton(onClick = { onAction(AppUpdateAction.Download) }) {
                    Text(stringResource(R.string.app_update_install_label))
                }

                is UpdateDownload.Running -> TextButton(onClick = {}, enabled = false) {
                    Text(stringResource(R.string.app_update_downloading_state))
                }
                is UpdateDownload.Ready -> TextButton(onClick = { onAction(AppUpdateAction.Install) }) {
                    Text(stringResource(R.string.app_update_installing_label))
                }

                is UpdateDownload.Failed -> TextButton(onClick = { onAction(AppUpdateAction.Download) }) {
                    Text(stringResource(R.string.common_retry))
                }
            }
        },
        dismissButton = {
            AppUpdateSecondaryButtons(
                notesUrl = offer.notesUrl,
                canPutOff = canPutOff,
                onOpenNotes = uriHandler::openUri,
                onPutOff = { onAction(AppUpdateAction.Dismiss) },
            )
        },
    )
}

@Composable
private fun AppUpdateMessage(offer: UpdateOffer, download: UpdateDownload) {
    Column {
        Text(
            text = stringResource(R.string.app_update_version_available_message, offer.version, offer.installedVersion),
            style = MaterialTheme.typography.bodyMedium,
        )

        if (offer.required) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.app_update_unsupported_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        when (download) {
            UpdateDownload.Idle -> Unit
            is UpdateDownload.Running -> {
                Spacer(Modifier.height(16.dp))

                val progress = download.progress

                if (progress == null) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            }

            is UpdateDownload.Ready -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.app_update_downloaded_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            is UpdateDownload.Failed -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = download.message.resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AppUpdateSecondaryButtons(
    notesUrl: String?,
    canPutOff: Boolean,
    onOpenNotes: (String) -> Unit,
    onPutOff: () -> Unit,
) {
    Row {
        if (notesUrl != null) {
            TextButton(onClick = { onOpenNotes(notesUrl) }) {
                Text(stringResource(R.string.app_update_whats_new_title))
            }
        }

        if (canPutOff) {
            TextButton(onClick = onPutOff) { Text(stringResource(R.string.app_update_later_label)) }
        }
    }
}

/**
 * Hands the APK to the installer of Android, which asks the user to confirm and, the first time, to allow this app to
 * install apps. Without an installer, which a device always has, the prompt stays and offers "Installer" again.
 */
private fun openInstaller(context: Context, apk: File) {
    val uri = FileProvider.getUriForFile(context, context.packageName + UPDATES_AUTHORITY_SUFFIX, apk)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, APK_MIME_TYPE)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)

    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // The prompt keeps its "Installer" button.
    }
}
