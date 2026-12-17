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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.novelrealm.client.model.ConversationRole
import com.novelrealm.client.model.MentionSuggestionResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.motion.rememberReducedMotion
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar

internal fun roleLabel(role: ConversationRole?): Int? = when (role) {
    ConversationRole.REPLIED_AUTHOR -> R.string.ui_mention_author_label
    ConversationRole.THREAD_PARTICIPANT -> R.string.ui_mention_participant_label
    ConversationRole.PASSAGE_COMMENTER -> R.string.ui_mention_passage_label
    ConversationRole.CHAPTER_COMMENTER -> R.string.ui_mention_chapter_label
    ConversationRole.UNKNOWN_DEFAULT_OPEN_API, null -> null
}

internal fun suggestionsAnnouncement(state: MentionSuggestionsUiState): UiText {
    val count = state.suggestions.size

    return when {
        count > 0 -> UiText.Plural(R.plurals.ui_mention_suggested_count, count)
        state.loading -> UiText.Resource(R.string.ui_mention_searching_state)
        else -> UiText.Resource(R.string.ui_mention_no_match_empty)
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
    val role = roleLabel(suggestion.role)?.let { stringResource(it) }
    val accent = MaterialTheme.colorScheme.primary
    val pseudo = remember(suggestion.pseudo, query, accent) { emphasised(suggestion.pseudo, query, accent) }
    val description = listOfNotNull(suggestion.pseudo, role).joinToString(", ")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MentionPickerStyle.RowHeight)
            .clickable(onClickLabel = stringResource(R.string.ui_mention_member_description, suggestion.pseudo),
                role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = MentionPickerStyle.RowPadding),
    ) {
        UserAvatar(
            identity = AvatarIdentity(suggestion.id, suggestion.pseudo, suggestion.avatarUrl),
            size = MentionPickerStyle.AvatarSize,
        )

        Spacer(Modifier.width(MentionPickerStyle.AvatarGap))
        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.weight(1f)) {
            NrText(NrTextRole.Body, pseudo,
                options = NrTextOptions(fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis))

            if (role != null) {
                NrText(NrTextRole.Meta, role, options = NrTextOptions(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = MentionPickerStyle.ROLE_ALPHA),
                        maxLines = 1))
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
                Column(verticalArrangement = Arrangement.spacedBy(NrSocialGeometry.lineGap)) {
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
        NrIcon(NrIconSpec(Icons.Outlined.PersonSearch, null), Modifier.size(NrSpace.xl),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.width(MentionPickerStyle.AvatarGap))
        NrText(NrTextRole.Secondary, stringResource(R.string.ui_mention_no_match_empty),
            options = NrTextOptions(color = MaterialTheme.colorScheme.onSurfaceVariant))
    }
}
