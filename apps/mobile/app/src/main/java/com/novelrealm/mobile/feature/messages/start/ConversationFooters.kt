package com.novelrealm.mobile.feature.messages.start

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

/** In place of the field while a request waits for its answer. */
@Composable
internal fun OutgoingFooter(peer: String, modifier: Modifier = Modifier) =
    FooterLine(stringResource(com.novelrealm.mobile.R.string.messages_start_outgoing_request, peer), modifier)

/** In place of the field for a member who accepts no message from the reader. */
@Composable
internal fun ClosedFooter(peer: String, modifier: Modifier = Modifier) =
    FooterLine(stringResource(com.novelrealm.mobile.R.string.messages_start_closed_member, peer), modifier)

/** Above the field of a first message to a member who does not follow the reader: where it will arrive. */
@Composable
internal fun RequestNotice(peer: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Row(modifier.fillMaxWidth().background(colors.background).padding(horizontal = NrSpace.xl)
        .padding(top = NrSpace.sm), horizontalArrangement = Arrangement.spacedBy(NrSpace.sm),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Inbox, null, Modifier.size(NrSize.iconMeta), colors.onSurfaceVariant)
        Text(stringResource(com.novelrealm.mobile.R.string.messages_start_request_notice, peer),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun FooterLine(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(NrSpace.lg),
        MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}
