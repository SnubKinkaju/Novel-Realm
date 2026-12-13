// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.storage

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.offline.StorageSpace
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import com.novelrealm.mobile.feature.settings.downloads.DownloadSettingsAction
import com.novelrealm.mobile.feature.settings.downloads.DownloadSettingsViewModel

/** Mihon's « Données et stockage »: the gauge of the storage, and the deletion of every download, asked first. */
@Composable
internal fun StorageSettingsScreen(onBack: (() -> Unit)?, modifier: Modifier = Modifier,
    viewModel: DownloadSettingsViewModel = viewModel(factory = DownloadSettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val format = LocalContext.current::fileSize
    var confirm by rememberSaveable { mutableStateOf(false) }
    ReloadEffect { viewModel.onAction(DownloadSettingsAction.Refresh) }

    PreferenceScaffold(NrTopBarSpec(stringResource(R.string.settings_storage_title), onBack),
        storagePreferences(state.space, format) {
        confirm = true
    }, modifier)

    if (confirm) {
        NrConfirmDialog(NrConfirmation(stringResource(R.string.settings_delete_downloads_confirm),
            stringResource(R.string.settings_delete_downloads_warning), stringResource(R.string.common_delete),
            destructive = true),
            NrConfirmEvents({
                confirm = false
                viewModel.onAction(DownloadSettingsAction.DeleteAll)
            }, { confirm = false }))
    }
}

@Composable
internal fun storageSearchScreen(
    viewModel: DownloadSettingsViewModel = viewModel(factory = DownloadSettingsViewModel.Factory),
): List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    return storagePreferences(state.space, LocalContext.current::fileSize) {}
}

@Composable
internal fun storagePreferences(space: StorageSpace?, format: (Long) -> String, onDeleteAll: () -> Unit):
    List<Preference> {
    val used = space?.used?.let(format)
    val usedSubtitle = if (used == null) null else stringResource(R.string.settings_storage_used_message, used)

    return listOf(
    Preference.Group(stringResource(R.string.settings_storage_usage_title), listOf(
        Preference.Custom(stringResource(R.string.settings_storage_internal_label),
            stringResource(R.string.settings_storage_available_label)) { StorageInfo(space, format) },
        Preference.Text(stringResource(R.string.settings_delete_downloads_label), PreferenceOptions(
            subtitle = usedSubtitle,
            enabled = (space?.used ?: 0L) > 0L),
            onClick = onDeleteAll),
    )),
    )
}
