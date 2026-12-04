package com.novelrealm.mobile.core.ui.mention

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.client.model.UserSearchResponse
import com.novelrealm.mobile.core.network.resolveImageUrl

private const val PILL_CORNER_PERCENT = 50
private const val CHIP_BACKGROUND_ALPHA = 0.1f
private const val INITIAL_BACKGROUND_ALPHA = 0.2f
private const val MISSING_INITIAL = "?"
private val AVATAR_SIZE = 22.dp

/**
 * The suggestions, laid right above the input as a horizontal row of chips rather than a vertical list, so that they
 * never cover the discussion being read.
 */
@Composable
fun MentionSuggestionRow(
    suggestions: List<UserSearchResponse>,
    onPick: (UserSearchResponse) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (suggestions.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(bottom = 8.dp),
    ) {
        suggestions.forEach { user ->
            SuggestionChip(user = user, onClick = { onPick(user) })
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
private fun SuggestionChip(user: UserSearchResponse, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = CHIP_BACKGROUND_ALPHA),
        shape = RoundedCornerShape(PILL_CORNER_PERCENT),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(PILL_CORNER_PERCENT))
                .clickable(onClick = onClick)
                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        ) {
            SuggestionAvatar(user)
            Spacer(Modifier.width(6.dp))
            Text(
                text = user.pseudo,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SuggestionAvatar(user: UserSearchResponse) {
    val avatar = resolveImageUrl(user.avatarUrl)

    if (avatar != null) {
        AsyncImage(
            model = avatar,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(AVATAR_SIZE).clip(CircleShape),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(AVATAR_SIZE)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = INITIAL_BACKGROUND_ALPHA)),
        ) {
            Text(
                text = user.pseudo.take(1).uppercase().ifBlank { MISSING_INITIAL },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
