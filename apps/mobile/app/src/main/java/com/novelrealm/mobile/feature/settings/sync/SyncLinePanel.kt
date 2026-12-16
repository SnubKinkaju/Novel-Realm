package com.novelrealm.mobile.feature.settings.sync

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preference.TextPreferenceWidget
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.date.relativeTimeLabel
import java.time.Instant

/**
 * The quiet line of the sync, first in the Settings while an account is signed in: "Last sync: 2 d ago · 37 changes
 * waiting · 2 refused". A tap syncs now.
 */
@Composable
internal fun SyncLinePanel(
    modifier: Modifier = Modifier,
    viewModel: SyncLineViewModel = viewModel(factory = SyncLineViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (!state.visible) return

    SyncLineContent(state, modifier) { viewModel.onAction(SyncLineAction.SyncNow) }
}

@Composable
internal fun SyncLineContent(state: SyncLineUiState, modifier: Modifier = Modifier, onSyncNow: () -> Unit) {
    val last = state.lastSyncAt?.let { relativeTimeLabel(Instant.ofEpochMilli(it).toString()).resolve() }
    val parts = listOfNotNull(
        last?.let { stringResource(R.string.settings_sync_last_label, it) }
            ?: stringResource(R.string.settings_sync_never_label),
        pluralStringResource(R.plurals.settings_sync_pending_count, state.pending.toInt(), state.pending)
            .takeIf { state.pending > 0 },
        pluralStringResource(R.plurals.settings_sync_refused_count, state.refused.toInt(), state.refused)
            .takeIf { state.refused > 0 },
        stringResource(R.string.settings_sync_failing_label).takeIf { state.failing },
    )

    TextPreferenceWidget(stringResource(R.string.settings_sync_title), modifier,
        PreferenceOptions(parts.joinToString(" · "), Icons.Rounded.Sync), onSyncNow)
}
