// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.downloads

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.download.DownloadQueue
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preference.SwitchPreferenceWidget
import com.novelrealm.mobile.core.designsystem.preference.TextPreferenceWidget
import com.novelrealm.mobile.core.designsystem.preference.TogglePreference

/**
 * The head of Mihon's More tab, above the categories of the settings: « Téléchargés uniquement », then the download
 * queue with what it holds.
 */
@Composable
internal fun DownloadShortcutsPanel(onOpenQueue: () -> Unit, modifier: Modifier = Modifier,
    viewModel: DownloadSettingsViewModel = viewModel(factory = DownloadSettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
    val downloadedOnly = TogglePreference("Téléchargés uniquement", settings.downloadedOnly, PreferenceOptions(
        subtitle = "Filtrer tous les romans de la bibliothèque", icon = Icons.Rounded.CloudOff))

    Column(modifier) {
        SwitchPreferenceWidget(downloadedOnly, {
            viewModel.onAction(DownloadSettingsAction.Change(settings.copy(downloadedOnly = it)))
        })

        HorizontalDivider()
        TextPreferenceWidget("File de téléchargement", options = PreferenceOptions(subtitle = queueSummary(state.queue),
            icon = Icons.Rounded.Download), onPreferenceClick = onOpenQueue)
    }
}

/** Mihon's summary of the queue: nothing while it is empty, « En pause », the chapters left, or both. */
internal fun queueSummary(queue: DownloadQueue): String? {
    val left = queue.items.size
    val pending = if (left == 1) "1 restant" else "$left restants"

    return when {
        left == 0 -> null
        queue.paused -> "En pause • $pending"
        else -> pending
    }
}
