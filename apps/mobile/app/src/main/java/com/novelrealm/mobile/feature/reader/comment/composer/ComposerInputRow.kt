package com.novelrealm.mobile.feature.reader.comment.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsAction
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsUiState

/** The longest message; it must match `ChapterComment.MAX_BODY_LENGTH` on the server, which is the one that refuses. */
internal const val MAX_COMMENT_LENGTH = 2_000

private const val DRAFT_MAX_LINES = 6
private const val BUBBLE_ALPHA = 0.55f
private const val PLACEHOLDER_ALPHA = 0.7f
private const val DISABLED_CONTAINER_ALPHA = 0.12f
private const val DISABLED_CONTENT_ALPHA = 0.38f

/** The height of a one-line bubble, which the GIF and send buttons share so that the three line up. */
private val ControlHeight = 46.dp

/** The bubble grows with the text, then scrolls within itself: unbounded, a long message would cover the screen. */
private val BubbleMaxHeight = 148.dp

/**
 * The GIF button when it applies, a growing bubble, and the send button. The bubble is a [BasicTextField] in a rounded
 * surface rather than an `OutlinedTextField`, whose 56 dp minimum and inner margins, meant for a floating label, left
 * the cursor high in a frame too large. The bubble has the height of the buttons and the row aligns on the bottom: on
 * one line the three stand side by side, and as the text grows the bubble rises while their bases stay aligned.
 */
@Composable
internal fun ComposerInputRow(
    uiState: ChapterCommentsUiState,
    onAction: (ChapterCommentsAction) -> Unit,
    focusRequester: FocusRequester,
) {
    Row(verticalAlignment = Alignment.Bottom) {
        if (uiState.canAttachGif) {
            GifButton(onClick = { onAction(ChapterCommentsAction.OpenGifPicker) })
            Spacer(Modifier.width(8.dp))
        }

        DraftBubble(
            draft = uiState.draft,
            onDraftChange = { draft -> onAction(ChapterCommentsAction.ChangeDraft(draft)) },
            focusRequester = focusRequester,
            modifier = Modifier.weight(1f),
        )

        Spacer(Modifier.width(10.dp))
        SendButton(
            enabled = uiState.canSend,
            sending = uiState.isSending,
            onClick = { onAction(ChapterCommentsAction.Send) },
        )
    }
}

/** The size of the send button, in a muted version. */
@Composable
private fun GifButton(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(ControlHeight)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = BUBBLE_ALPHA))
            .clickable(onClick = onClick),
    ) {
        Icon(
            imageVector = Icons.Outlined.GifBox,
            contentDescription = "Joindre un GIF",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** The limit holds while typing, not only on the server: learning on sending that the text is too long is the worst. */
@Composable
private fun DraftBubble(
    draft: String,
    onDraftChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = BUBBLE_ALPHA),
        shape = RoundedCornerShape(23.dp),
        modifier = modifier.heightIn(min = ControlHeight, max = BubbleMaxHeight),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (draft.isEmpty()) {
                Text(
                    text = "Écris ton message…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = PLACEHOLDER_ALPHA),
                )
            }

            BasicTextField(
                value = draft,
                onValueChange = { if (it.length <= MAX_COMMENT_LENGTH) onDraftChange(it) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = DRAFT_MAX_LINES,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
    }
}

/**
 * A filled disc rather than a bare icon: a bare icon has no edge to rest on the bubble and seemed to float, while a
 * disc of the height of a one-line bubble reads as its continuation.
 */
@Composable
private fun SendButton(enabled: Boolean, sending: Boolean, onClick: () -> Unit) {
    val active = enabled || sending
    val container = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTAINER_ALPHA)
    }

    val content = if (active) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(ControlHeight)
            .clip(CircleShape)
            .background(container)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        if (sending) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = content)
        } else {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = "Publier",
                tint = content,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
