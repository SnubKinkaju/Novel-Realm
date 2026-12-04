package com.novelrealm.mobile.ui.reader.passage.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.data.repository.passage.PassageRepository

private const val REPLY_PREFIX = "Réponse à"
private const val UNKNOWN_AUTHOR = "ce message"
private const val CANCEL_REPLY_DESCRIPTION = "Annuler la réponse"
private const val SPOILER_LABEL = "Spoiler"

/** The length counter appears once the draft passes this share of the maximum length. */
private const val COUNTER_VISIBLE_FROM_PERCENT = 80
private const val PERCENT = 100

private const val REPLY_BACKGROUND_ALPHA = 0.1f
private const val ACTIVE_CHIP_ALPHA = 0.16f
private const val IDLE_CHIP_ALPHA = 0.06f
private const val PILL_CORNER_PERCENT = 50

/** Who the draft answers, above the field: once published, it is too late to notice the wrong target. */
@Composable
internal fun ReplyBanner(pseudo: String?, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = REPLY_BACKGROUND_ALPHA))
            .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
    ) {
        Text(
            text = "$REPLY_PREFIX ${pseudo ?: UNKNOWN_AUTHOR}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = CANCEL_REPLY_DESCRIPTION,
            tint = accent,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onCancel)
                .padding(5.dp)
                .size(13.dp),
        )
    }
}

@Composable
internal fun SpoilerRow(draftLength: Int, spoiler: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
    ) {
        ComposerChip(label = SPOILER_LABEL, active = spoiler, onClick = onToggle)
        Spacer(Modifier.weight(1f))

        if (draftLength > PassageRepository.MAX_BODY_LENGTH * COUNTER_VISIBLE_FROM_PERCENT / PERCENT) {
            Text(
                text = "$draftLength / ${PassageRepository.MAX_BODY_LENGTH}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ComposerChip(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val background = if (active) {
        colors.primary.copy(alpha = ACTIVE_CHIP_ALPHA)
    } else {
        colors.onSurface.copy(alpha = IDLE_CHIP_ALPHA)
    }

    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        color = if (active) colors.primary else colors.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(PILL_CORNER_PERCENT))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 6.dp),
    )
}
