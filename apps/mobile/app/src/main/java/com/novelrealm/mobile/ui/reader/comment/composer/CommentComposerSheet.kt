package com.novelrealm.mobile.ui.reader.comment.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.ui.mention.MentionSuggestionRow
import com.novelrealm.mobile.ui.reader.comment.discussion.ChapterCommentsUiState
import com.novelrealm.mobile.ui.reader.comment.discussion.ComposerTarget

private const val PILL_PERCENT = 50
private const val HANDLE_ALPHA = 0.35f
private const val GIF_THUMBNAIL_ALPHA = 0.06f

/** The counter shows only near the limit, from four fifths of it: shown all the time, it would only fill space. */
private const val COUNTER_THRESHOLD = MAX_COMMENT_LENGTH * 4 / 5

/** What the composer sheet lets the reader do; the reader screen wires each action to its ViewModel. */
data class CommentComposerActions(
    val onDraftChange: (String) -> Unit,
    val onSend: () -> Unit,
    val onClose: () -> Unit,
    val onPickMention: (UserSearchDto) -> Unit,
    val onOpenGifPicker: () -> Unit,
    val onRemoveGif: () -> Unit,
)

/**
 * The sheet where a chapter comment is written, laid over the page: the only part of the discussion that leaves the
 * flow of the chapter (see `ChapterCommentsSection`). It wears the Material surface of the other reader sheets, being a
 * floating surface rather than a piece of the page.
 *
 * The sheet sets one bottom inset, the larger of the keyboard and the navigation bar. `imePadding()` followed by
 * `navigationBarsPadding()` would add both, opening an empty band under the field while the keyboard is up; and the
 * inset holds only because the manifest declares `adjustResize`: Android would otherwise move the whole window and the
 * inset would add to that move, pushing the sheet off the top of the screen.
 */
@Composable
fun CommentComposerSheet(
    state: ChapterCommentsUiState,
    actions: CommentComposerActions,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 6.dp,
        shadowElevation = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            // Swallows the taps: the reader toggles its bars on any tap that reaches the page beneath.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 14.dp)
                .padding(top = 10.dp, bottom = 12.dp),
        ) {
            SheetHandle()
            Spacer(Modifier.height(12.dp))
            ComposerHeader(target = state.target, onClose = actions.onClose)
            state.sendError?.let { ComposerError(it) }
            Spacer(Modifier.height(10.dp))
            state.attachedGif?.let { gif ->
                AttachedGifPreview(
                    previewUrl = gif.previewUrl.ifBlank { gif.url },
                    onRemove = actions.onRemoveGif,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            MentionSuggestionRow(suggestions = state.mentionSuggestions, onPick = actions.onPickMention)
            ComposerInputRow(state, actions, focusRequester)

            if (state.draft.length > COUNTER_THRESHOLD) {
                LengthCounter(length = state.draft.length, modifier = Modifier.align(Alignment.End))
            }
        }
    }
}

/** The preview of the attached GIF: a still thumbnail, and a cross to remove it. */
@Composable
fun AttachedGifPreview(previewUrl: String, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = GIF_THUMBNAIL_ALPHA)),
        ) {
            AsyncImage(
                model = previewUrl,
                contentDescription = "GIF joint",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }

        Spacer(Modifier.width(10.dp))
        Text(
            text = "GIF joint",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )

        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Retirer le GIF",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onRemove)
                .padding(6.dp)
                .size(16.dp),
        )
    }
}

/** The handle of the sheet, as on the settings sheet: the two reader sheets open alike, so they look alike. */
@Composable
private fun SheetHandle() {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(width = 38.dp, height = 4.dp)
                .clip(RoundedCornerShape(PILL_PERCENT))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA)),
        )
    }
}

/** The title of the sheet, and a cross rather than "Annuler": it sits in the corner where it is looked for. */
@Composable
private fun ComposerHeader(target: ComposerTarget, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = composerTitle(target),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp),
        )

        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Fermer",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onClose)
                .padding(8.dp)
                .size(18.dp),
        )
    }
}

internal fun composerTitle(target: ComposerTarget): String = when (target) {
    ComposerTarget.NewThread -> "Ton avis sur ce chapitre"
    is ComposerTarget.Reply -> target.toPseudo?.let { "Réponse à $it" } ?: "Réponse au fil"
    is ComposerTarget.Edit -> "Modifier ton message"
}

@Composable
private fun ComposerError(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(start = 6.dp, top = 8.dp),
    )
}

/** Aligned on the right edge of the bubble rather than of the send button, which takes 46 dp plus a 10 dp gap. */
@Composable
private fun LengthCounter(length: Int, modifier: Modifier = Modifier) {
    Text(
        text = "$length / $MAX_COMMENT_LENGTH",
        style = MaterialTheme.typography.labelSmall,
        color = if (length >= MAX_COMMENT_LENGTH) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = modifier.padding(top = 6.dp, end = 56.dp),
    )
}
