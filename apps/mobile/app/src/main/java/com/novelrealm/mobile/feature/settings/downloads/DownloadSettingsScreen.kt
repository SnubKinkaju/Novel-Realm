// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.downloads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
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
    PreferenceScaffold(NrTopBarSpec(stringResource(R.string.settings_downloads_title), onBack),
        downloadPreferences(state.settings) {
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
@Composable
internal fun downloadPreferences(settings: DownloadSettings, change: (DownloadSettings) -> Unit): List<Preference> =
    listOf(
        Preference.Switch(stringResource(R.string.settings_download_wifi_only_label), settings.wifiOnly,
            { change(settings.copy(wifiOnly = it)) }),
        Preference.Group(stringResource(R.string.settings_chapter_removal_title), listOf(
            Preference.Switch(stringResource(R.string.settings_after_marked_read_label), settings.deleteAfterRead,
                { change(settings.copy(deleteAfterRead = it)) }),
        )),
        Preference.Group(stringResource(R.string.settings_auto_download_title), listOf(
            Preference.Switch(stringResource(R.string.settings_download_new_chapters_label),
                settings.downloadNewChapters,
                { change(settings.copy(downloadNewChapters = it)) },
                PreferenceOptions(stringResource(R.string.settings_followed_novels_label))),
        )),
    )
