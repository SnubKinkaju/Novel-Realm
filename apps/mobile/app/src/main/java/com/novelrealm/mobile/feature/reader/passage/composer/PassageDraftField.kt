package com.novelrealm.mobile.ui.reader.passage.composer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.data.repository.passage.PassageRepository
import com.novelrealm.mobile.ui.reader.passage.social.PassageSocialUiState

private const val REPLY_PLACEHOLDER = "Ta réponse…"
private const val COMMENT_PLACEHOLDER = "Ajouter un commentaire…"
private const val ADD_GIF_DESCRIPTION = "Ajouter un GIF"
private const val MENTION_DESCRIPTION = "Mentionner quelqu'un"

private const val FIELD_BACKGROUND_ALPHA = 0.06f
private const val PLACEHOLDER_ALPHA = 0.7f
private const val MAX_VISIBLE_LINES = 4

@Composable
internal fun ComposerField(
    state: PassageSocialUiState,
    actions: PassageComposerActions,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = FIELD_BACKGROUND_ALPHA),
        shape = RoundedCornerShape(23.dp),
        modifier = modifier.heightIn(min = 46.dp, max = 120.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            DraftTextField(
                draft = state.draft,
                placeholder = if (state.replyTo != null) REPLY_PLACEHOLDER else COMMENT_PLACEHOLDER,
                onDraftChange = actions.onDraftChange,
                modifier = Modifier.weight(1f),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 8.dp, bottom = 11.dp),
            ) {
                if (state.gifAvailable && state.attachedGif == null) {
                    ComposerIcon(Icons.Outlined.GifBox, ADD_GIF_DESCRIPTION, actions.onOpenGifPicker)
                }

                ComposerIcon(Icons.Outlined.AlternateEmail, MENTION_DESCRIPTION, actions.onInsertMention)
            }
        }
    }
}

@Composable
private fun DraftTextField(
    draft: String,
    placeholder: String,
    onDraftChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
    ) {
        if (draft.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = PLACEHOLDER_ALPHA),
            )
        }

        BasicTextField(
            value = draft,
            onValueChange = { text -> if (text.length <= PassageRepository.MAX_BODY_LENGTH) onDraftChange(text) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            maxLines = MAX_VISIBLE_LINES,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ComposerIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(4.dp)
            .size(21.dp),
    )
}
