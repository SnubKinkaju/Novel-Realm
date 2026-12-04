package com.novelrealm.mobile.feature.reader.passage.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.mobile.core.network.resolveImageUrl
import com.novelrealm.mobile.core.ui.mention.MentionSuggestionRow
import com.novelrealm.mobile.feature.reader.comment.composer.AttachedGifRow
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialAction
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialUiState

private const val UNKNOWN_INITIAL = "?"
private const val INITIAL_BACKGROUND_ALPHA = 0.1f
private const val INITIAL_ALPHA = 0.7f

private const val SEND_DESCRIPTION = "Publier"
private const val DISABLED_BACKGROUND_ALPHA = 0.12f
private const val DISABLED_ICON_ALPHA = 0.38f

private val AvatarSize = 34.dp
private val SendIconSize = 20.dp

/**
 * The input of a passage comment, the same bubble as the composer of the end-of-chapter discussion.
 *
 * The keyboard does not rise on its own: the reader opens the thread to read it, and a keyboard would cover half of
 * it. It appears when the field is touched, once the reader decides to write.
 */
@Composable
internal fun PassageComposerSection(
    uiState: PassageSocialUiState,
    onAction: (PassageSocialAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        uiState.attachedGif?.let { gif ->
            AttachedGifRow(
                previewUrl = gif.previewUrl.ifBlank { gif.url },
                onRemove = { onAction(PassageSocialAction.RemoveGif) },
            )

            Spacer(Modifier.height(8.dp))
        }

        MentionSuggestionRow(
            suggestions = uiState.mentionSuggestions,
            onPick = { user -> onAction(PassageSocialAction.PickMention(user)) },
        )

        uiState.replyTo?.let { target ->
            ReplyBanner(pseudo = target.pseudo, onCancel = { onAction(PassageSocialAction.CancelReply) })
        }

        // The spoiler chip appears once the reader writes: it is while writing that one notices saying too much.
        if (uiState.draft.isNotEmpty()) {
            SpoilerRow(
                draftLength = uiState.draft.length,
                spoiler = uiState.spoiler,
                onToggle = { onAction(PassageSocialAction.ToggleSpoiler) },
            )
        }

        Row(verticalAlignment = Alignment.Bottom) {
            ComposerAvatar(
                avatarUrl = uiState.myAvatarUrl,
                pseudo = uiState.myPseudo,
                modifier = Modifier.padding(bottom = 4.dp),
            )

            Spacer(Modifier.width(10.dp))
            PassageDraftField(uiState = uiState, onAction = onAction, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            SendButton(
                enabled = uiState.canSend,
                sending = uiState.isSending,
                onClick = { onAction(PassageSocialAction.Send) },
            )
        }
    }
}

/** The reader's avatar, or the initial of the pseudo while there is none. */
@Composable
private fun ComposerAvatar(avatarUrl: String?, pseudo: String?, modifier: Modifier = Modifier) {
    val resolved = resolveImageUrl(avatarUrl)

    if (resolved != null) {
        AsyncImage(
            model = resolved,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(AvatarSize)
                .clip(CircleShape),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(AvatarSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = INITIAL_BACKGROUND_ALPHA)),
        ) {
            Text(
                text = pseudo.orEmpty().take(1).uppercase().ifBlank { UNKNOWN_INITIAL },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = INITIAL_ALPHA),
            )
        }
    }
}

/** The round publish button, which keeps its colour and shows a spinner while the comment is sent. */
@Composable
private fun SendButton(enabled: Boolean, sending: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val background = if (enabled || sending) {
        colors.primary
    } else {
        colors.onSurface.copy(alpha = DISABLED_BACKGROUND_ALPHA)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        if (sending) {
            CircularProgressIndicator(
                modifier = Modifier.size(SendIconSize),
                strokeWidth = 2.dp,
                color = colors.onPrimary,
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = SEND_DESCRIPTION,
                tint = if (enabled) colors.onPrimary else colors.onSurface.copy(alpha = DISABLED_ICON_ALPHA),
                modifier = Modifier.size(SendIconSize),
            )
        }
    }
}
