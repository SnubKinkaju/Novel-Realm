package com.novelrealm.mobile.feature.messages.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.button.NrPillButton
import com.novelrealm.mobile.core.designsystem.button.NrPillSpec
import com.novelrealm.mobile.core.designsystem.button.NrPillStyle
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgress
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.sheet.NrSheet
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

private val Reasons = listOf("Harcèlement", "Contenu inapproprié", "Spam", "Autre motif")

/** A report on its way: of the conversation when [messageId] is null; [sending] is the reason being sent. */
internal data class ReportStep(val messageId: Long? = null, val sending: String? = null, val sent: Boolean = false,
    val failed: Boolean = false)

internal data class ReportEvents(val onReason: (String) -> Unit, val onBlock: () -> Unit, val onClose: () -> Unit)

/** The report as a sheet of its own, from a message or from a request of the list. */
@Composable
internal fun ReportSheet(step: ReportStep, peer: String, events: ReportEvents) {
    NrSheet(NrSheetSpec("Signaler"), events.onClose) { ReportContent(step, peer, events) }
}

/** The reasons, sent at the first tap, then the thanks with the way to block. */
@Composable
internal fun ReportContent(step: ReportStep, peer: String, events: ReportEvents) {
    if (step.sent) {
        ReportThanks(peer, events)

        return
    }

    Column(Modifier.fillMaxWidth()) {
        val subject = if (step.messageId == null) "cette conversation" else "ce message"
        SheetLine("Pourquoi signalez-vous $subject ?")

        Reasons.forEach { reason ->
            NrListRow(NrRowSpec(reason, onClick = { events.onReason(reason) }, enabled = step.sending == null),
                trailing = { if (step.sending == reason) NrProgress(Modifier.size(NrSize.iconCompact)) })
        }

        if (step.failed) {
            SheetLine("Le signalement n'a pas pu être envoyé. Touchez un motif pour réessayer.", error = true)
        }
    }
}

@Composable
private fun ReportThanks(peer: String, events: ReportEvents) {
    Column(Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        Icon(Icons.Outlined.CheckCircle, null, Modifier.size(NrSize.iconState), MaterialTheme.colorScheme.primary)
        Text("Merci, c'est signalé.", color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium)
        Text("Notre équipe va examiner ce signalement.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        PillRow {
            NrPillButton(NrPillSpec("Bloquer $peer", NrPillStyle.Outlined), events.onBlock)
            NrPillButton(NrPillSpec("Fermer"), events.onClose)
        }
    }
}

@Composable
internal fun SheetLine(text: String, error: Boolean = false) {
    Text(text, Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium)
}

/** Pills at the end of a sheet, 8 dp apart. */
@Composable
internal fun PillRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = NrSpace.sm), Arrangement.spacedBy(NrSpace.sm, Alignment.End)) {
        content()
    }
}
