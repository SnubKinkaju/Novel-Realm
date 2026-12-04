package com.novelrealm.mobile.ui.detail.header

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDetailDto
import java.util.Locale

private const val STATUS_COMPLETED = "COMPLETED"
private const val STATUS_ONGOING = "ONGOING"

private const val COMPLETED_LABEL = "Terminé"
private const val ONGOING_LABEL = "En cours"
private const val UNKNOWN_STATUS_LABEL = "Statut inconnu"

private const val TITLE_MAX_LINES = 3
private const val TITLE_LINE_HEIGHT_SCALE = 1.1f
private const val META_ALPHA = 0.82f

/** White rather than a theme color: the banner is dark in both themes, where a light-theme gray would not read. */
@Composable
internal fun NovelSummary(novel: NovelDetailDto, chapterCount: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = novel.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = TITLE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            color = Color.White,
            lineHeight = MaterialTheme.typography.headlineMedium.fontSize * TITLE_LINE_HEIGHT_SCALE,
        )
        if (!novel.author.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            MetaLine(icon = Icons.Filled.Person, text = novel.author)
        }
        Spacer(Modifier.height(5.dp))
        MetaLine(
            icon = if (novel.status == STATUS_COMPLETED) Icons.Filled.DoneAll else Icons.Filled.Schedule,
            text = statusLine(novel.status, chapterCount),
        )
        if (novel.ratingCount > 0) {
            Spacer(Modifier.height(5.dp))
            MetaLine(
                icon = Icons.Filled.Star,
                text = "%.1f · %d avis".format(Locale.getDefault(), novel.averageRating, novel.ratingCount),
                iconTint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun MetaLine(icon: ImageVector, text: String, iconTint: Color? = null) {
    val muted = Color.White.copy(alpha = META_ALPHA)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = iconTint ?: muted)
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun statusLine(status: String?, chapterCount: Int): String {
    val label = when (status) {
        STATUS_COMPLETED -> COMPLETED_LABEL
        STATUS_ONGOING -> ONGOING_LABEL
        else -> UNKNOWN_STATUS_LABEL
    }

    return if (chapterCount > 0) "$label · $chapterCount ch." else label
}
