package com.novelrealm.mobile.feature.messages.requests

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.button.NrPillButton
import com.novelrealm.mobile.core.designsystem.button.NrPillSpec
import com.novelrealm.mobile.core.designsystem.button.NrPillStyle
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/** The answers to a request, in place of the field: block, refuse, or accept and write back. */
@Composable
internal fun RequestFooter(peer: String, busy: Boolean, events: RequestFooterEvents, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(NrSpace.lg),
        verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        Text("$peer ne verra pas que vous avez lu son message tant que vous n'aurez pas accepté.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(NrSpace.sm, Alignment.End)) {
            NrPillButton(NrPillSpec("Bloquer", NrPillStyle.Muted), events.block)
            NrPillButton(NrPillSpec("Refuser", NrPillStyle.Outlined, clickLabel = "Refuser la demande"),
                { if (!busy) events.answer(false) })
            NrPillButton(NrPillSpec("Accepter", busy = busy, clickLabel = "Accepter la demande"),
                { events.answer(true) })
        }
    }
}

internal data class RequestFooterEvents(val answer: (Boolean) -> Unit, val block: () -> Unit)
