package com.novelrealm.mobile.feature.member.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.client.model.FollowRequestSummaryResponse
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSize
import com.novelrealm.mobile.core.designsystem.badge.NrBadge
import com.novelrealm.mobile.core.designsystem.badge.NrBadgeSpec
import com.novelrealm.mobile.core.designsystem.gesture.NrPressActions
import com.novelrealm.mobile.core.designsystem.gesture.nrPress
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

private const val NAMED = 2

/** « Ilyas, Bastien et 1 autre » for the requests received, else « 2 demandes envoyées »; singular under two. */
internal fun requestsLine(summary: FollowRequestSummaryResponse): String {
    if (summary.received == 0L) {
        val plural = if (summary.sent > 1) "s" else ""

        return "${summary.sent} demande$plural envoyée$plural"
    }

    val names = summary.faces.take(NAMED).map { it.pseudo }
    val others = summary.received - names.size

    return when {
        others <= 0 && names.size > 1 -> "${names.dropLast(1).joinToString(", ")} et ${names.last()}"
        others <= 0 -> names.joinToString(", ")
        else -> "${names.joinToString(", ")} et $others autre${if (others > 1) "s" else ""}"
    }
}

/** The first row of the owner's « Abonnés » while requests wait, received or sent: it opens them. */
@Composable
internal fun RequestsRow(summary: FollowRequestSummaryResponse, open: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Row(modifier.fillMaxWidth().nrPress(NrPressActions("Voir les demandes", open, "", null))
        .padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(NrAvatarSize.list).background(colors.surfaceContainerHigh, NrShape.circle),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.PersonAddAlt, null, Modifier.size(NrSize.iconAction), tint = colors.onSurfaceVariant)
        }

        Column(Modifier.weight(1f)) {
            Text("Demandes d’abonnement", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(requestsLine(summary), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        if (summary.received > 0) {
            val plural = if (summary.received > 1) "s" else ""

            NrBadge(NrBadgeSpec.Count(summary.received, description = "${summary.received} demande$plural en attente"))
        }

        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(NrSize.iconInline),
            tint = colors.onSurfaceVariant)
    }
}
