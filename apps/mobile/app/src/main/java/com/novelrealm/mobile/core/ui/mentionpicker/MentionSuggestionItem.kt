package com.novelrealm.mobile.core.ui.mentionpicker

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.ConversationRole
import com.novelrealm.client.model.MentionSuggestionResponse
import com.novelrealm.mobile.core.designsystem.motion.rememberReducedMotion
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar

internal const val NO_MATCH_TEXT = "Aucun lecteur trouvé"

internal fun roleLabel(role: ConversationRole?): String? = when (role) {
    ConversationRole.REPLIED_AUTHOR -> "Auteur du commentaire"
    ConversationRole.THREAD_PARTICIPANT -> "Dans la discussion"
    ConversationRole.PASSAGE_COMMENTER -> "A commenté ce passage"
    ConversationRole.CHAPTER_COMMENTER -> "A commenté ce chapitre"
    ConversationRole.UNKNOWN_DEFAULT_OPEN_API, null -> null
}

internal fun suggestionsAnnouncement(state: MentionSuggestionsUiState): String {
    val count = state.suggestions.size

    return when {
        count == 1 -> "1 lecteur suggéré"
        count > 1 -> "$count lecteurs suggérés"
        state.loading -> "Recherche de lecteurs"
        else -> NO_MATCH_TEXT
    }
}

internal fun emphasised(pseudo: String, query: String, accent: Color): AnnotatedString = buildAnnotatedString {
    append(pseudo)
    matchPseudo(pseudo, query)?.let { match ->
        addStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold), match.start, match.end)
    }
}

@Composable
internal fun MentionSuggestionItem(
    suggestion: MentionSuggestionResponse,
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val role = roleLabel(suggestion.role)
    val accent = MaterialTheme.colorScheme.primary
    val pseudo = remember(suggestion.pseudo, query, accent) { emphasised(suggestion.pseudo, query, accent) }
    val description = listOfNotNull(suggestion.pseudo, role).joinToString(", ")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MentionPickerStyle.RowHeight)
            .clickable(onClickLabel = "Mentionner ${suggestion.pseudo}", role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = MentionPickerStyle.RowPadding),
    ) {
        UserAvatar(
            identity = AvatarIdentity(suggestion.id, suggestion.pseudo, suggestion.avatarUrl),
            size = MentionPickerStyle.AvatarSize,
        )

        Spacer(Modifier.width(MentionPickerStyle.AvatarGap))
        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.weight(1f)) {
            Text(
                text = pseudo,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (role != null) {
                Text(
                    text = role,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MentionPickerStyle.ROLE_ALPHA),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun MentionSkeletonRows(modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    val brightest = if (reducedMotion) MentionPickerStyle.SKELETON_ALPHA_LOW else MentionPickerStyle.SKELETON_ALPHA_HIGH
    val pulse by rememberInfiniteTransition(label = "mentionSkeleton").animateFloat(
        initialValue = MentionPickerStyle.SKELETON_ALPHA_LOW,
        targetValue = brightest,
        animationSpec = infiniteRepeatable(tween(MentionPickerStyle.SKELETON_PULSE_MILLIS), RepeatMode.Reverse),
        label = "mentionSkeletonAlpha",
    )

    val shade = MaterialTheme.colorScheme.onSurface.copy(alpha = pulse)

    Column(modifier = modifier.padding(vertical = MentionPickerStyle.ListPadding)) {
        repeat(MentionPickerStyle.SKELETON_ROWS) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MentionPickerStyle.RowHeight)
                    .padding(horizontal = MentionPickerStyle.RowPadding),
            ) {
                Spacer(Modifier.size(MentionPickerStyle.AvatarSize).clip(CircleShape).background(shade))
                Spacer(Modifier.width(MentionPickerStyle.AvatarGap))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBar(width = MentionPickerStyle.SkeletonPseudoWidth, color = shade)
                    SkeletonBar(width = MentionPickerStyle.SkeletonRoleWidth, color = shade)
                }
            }
        }
    }
}

@Composable
private fun SkeletonBar(width: Dp, color: Color) {
    Spacer(
        Modifier
            .size(width = width, height = MentionPickerStyle.SkeletonBarHeight)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
internal fun MentionNoMatch(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MentionPickerStyle.RowHeight)
            .padding(horizontal = MentionPickerStyle.RowPadding),
    ) {
        Icon(
            imageVector = Icons.Outlined.PersonSearch,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )

        Spacer(Modifier.width(MentionPickerStyle.AvatarGap))
        Text(
            text = NO_MATCH_TEXT,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
