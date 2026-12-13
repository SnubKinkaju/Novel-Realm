package com.novelrealm.mobile.feature.messages.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.button.NrPillButton
import com.novelrealm.mobile.core.designsystem.button.NrPillSpec
import com.novelrealm.mobile.core.designsystem.button.NrPillStyle
import com.novelrealm.mobile.core.designsystem.sheet.NrSheet
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/** Blocking as a sheet of its own, from a request of the list. */
@Composable
internal fun BlockSheet(peer: String, busy: Boolean, events: BlockEvents) {
    NrSheet(NrSheetSpec(stringResource(com.novelrealm.mobile.R.string.messages_block_title)), events.onCancel) {
        BlockStep(peer, busy, events)
    }
}

/** What blocking does, said once, with the choice to go on. */
@Composable
internal fun BlockStep(peer: String, busy: Boolean, events: BlockEvents) {
    Column(Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        Text(stringResource(com.novelrealm.mobile.R.string.messages_block_confirm_title, peer),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium)
        Text(stringResource(com.novelrealm.mobile.R.string.messages_block_explanation, peer),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PillRow {
            NrPillButton(NrPillSpec(stringResource(com.novelrealm.mobile.R.string.common_cancel),
                NrPillStyle.Outlined), events.onCancel)
            NrPillButton(NrPillSpec(stringResource(com.novelrealm.mobile.R.string.messages_block_title),
                NrPillStyle.Danger, busy),
                { if (!busy) events.onBlock() })
        }
    }
}

internal data class BlockEvents(val onBlock: () -> Unit, val onCancel: () -> Unit)
