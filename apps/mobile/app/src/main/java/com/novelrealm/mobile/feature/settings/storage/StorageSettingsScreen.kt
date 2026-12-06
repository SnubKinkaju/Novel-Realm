// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.storage

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.offline.StorageSpace
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold
import com.novelrealm.mobile.feature.settings.downloads.DownloadSettingsAction
import com.novelrealm.mobile.feature.settings.downloads.DownloadSettingsViewModel

/** Mihon's « Données et stockage »: the gauge of the storage, and the deletion of every download, asked first. */
@Composable
internal fun StorageSettingsScreen(onBack: (() -> Unit)?, modifier: Modifier = Modifier,
    viewModel: DownloadSettingsViewModel = viewModel(factory = DownloadSettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirm by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(DownloadSettingsAction.Refresh) }

    PreferenceScaffold(NrTopBarSpec("Données et stockage", onBack), storagePreferences(state.space, ::fileSize) {
        confirm = true
    }, modifier)

    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("Supprimer tous les téléchargements ?") },
        text = { Text("Les chapitres téléchargés ne seront plus lisibles sans connexion.") },
        confirmButton = {
            TextButton({
                confirm = false
                viewModel.onAction(DownloadSettingsAction.DeleteAll)
            }) { Text("Supprimer") }
        },
        dismissButton = { TextButton({ confirm = false }) { Text("Annuler") } })
}

@Composable
internal fun storageSearchScreen(
    viewModel: DownloadSettingsViewModel = viewModel(factory = DownloadSettingsViewModel.Factory),
): List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    return storagePreferences(state.space, ::fileSize) {}
}

internal fun storagePreferences(space: StorageSpace?, format: (Long) -> String, onDeleteAll: () -> Unit):
    List<Preference> = listOf(
    Preference.Group("Utilisation du stockage", listOf(
        Preference.Custom("Stockage interne", "Espace disponible") { StorageInfo(space, format) },
        Preference.Text("Supprimer tous les téléchargements", PreferenceOptions(
            subtitle = space?.let { "Utilisé : ${format(it.used)}" }, enabled = (space?.used ?: 0L) > 0L),
            onClick = onDeleteAll),
    )),
)
