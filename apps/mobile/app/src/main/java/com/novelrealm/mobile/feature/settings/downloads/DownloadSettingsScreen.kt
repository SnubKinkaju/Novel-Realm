// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.downloads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.download.DownloadSettings
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.ui.settings.PreferenceScaffold

/** [onBack] is null beside the list of the settings on a tablet, which has no way back. */
@Composable
internal fun DownloadSettingsScreen(onBack: (() -> Unit)?, modifier: Modifier = Modifier,
    viewModel: DownloadSettingsViewModel = viewModel(factory = DownloadSettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PreferenceScaffold(NrTopBarSpec("Téléchargements", onBack), downloadPreferences(state.settings) {
        viewModel.onAction(DownloadSettingsAction.Change(it))
    }, modifier)
}

@Composable
internal fun downloadSearchScreen(
    viewModel: DownloadSettingsViewModel = viewModel(factory = DownloadSettingsViewModel.Factory),
): List<Preference> {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    return downloadPreferences(state.settings) {}
}

/** Mihon's download settings: Wi-Fi first, then the deletion of the chapters read and the automatic downloads. */
internal fun downloadPreferences(settings: DownloadSettings, change: (DownloadSettings) -> Unit): List<Preference> =
    listOf(
        Preference.Switch("Télécharger uniquement en Wi-Fi", settings.wifiOnly,
            { change(settings.copy(wifiOnly = it)) }),
        Preference.Group("Suppression des chapitres", listOf(
            Preference.Switch("Après avoir été marqué comme lu", settings.deleteAfterRead,
                { change(settings.copy(deleteAfterRead = it)) }),
        )),
        Preference.Group("Téléchargement automatique", listOf(
            Preference.Switch("Télécharger les nouveaux chapitres", settings.downloadNewChapters,
                { change(settings.copy(downloadNewChapters = it)) }, PreferenceOptions("Des romans suivis")),
        )),
    )
