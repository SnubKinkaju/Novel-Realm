package com.novelrealm.mobile.feature.novel.header

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val ADD_LABEL = "Ajouter"
private const val IN_LIBRARY_LABEL = "Dans ma biblio"
private const val GIVE_REVIEW_LABEL = "Donner un avis"

data class NovelActionSummary(
    val inLibrary: Boolean,
    val shelvesCount: Int,
    val reviewCount: Long,
)

private data class ActionButtonLook(
    val icon: ImageVector,
    val label: String,
    val active: Boolean,
)

@Composable
fun NovelActionRow(
    summary: NovelActionSummary,
    onOpenLibrary: () -> Unit,
    onOpenReviews: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
    ) {
        ActionButton(look = libraryLook(summary), onClick = onOpenLibrary, modifier = Modifier.weight(1f))
        ActionButton(look = reviewsLook(summary.reviewCount), onClick = onOpenReviews, modifier = Modifier.weight(1f))
    }
}

private fun libraryLook(summary: NovelActionSummary): ActionButtonLook = ActionButtonLook(
    icon = if (summary.inLibrary) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
    label = when {
        !summary.inLibrary -> ADD_LABEL
        summary.shelvesCount > 0 -> "$IN_LIBRARY_LABEL (${summary.shelvesCount})"
        else -> IN_LIBRARY_LABEL
    },
    active = summary.inLibrary,
)

private fun reviewsLook(reviewCount: Long): ActionButtonLook = ActionButtonLook(
    icon = Icons.Filled.Star,
    label = if (reviewCount > 0) "Avis ($reviewCount)" else GIVE_REVIEW_LABEL,
    active = false,
)

@Composable
private fun ActionButton(look: ActionButtonLook, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tint = if (look.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
    ) {
        Icon(look.icon, contentDescription = look.label, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = look.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (look.active) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
