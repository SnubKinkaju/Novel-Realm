package com.novelrealm.mobile.core.ui.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.core.designsystem.field.DraftFieldState
import com.novelrealm.mobile.core.designsystem.field.rememberDraftFieldState
import com.novelrealm.mobile.core.designsystem.keyboard.rememberKeyboardOpening
import com.novelrealm.mobile.core.designsystem.keyboard.revealedBy
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette

private const val DRAFT_MAX_LINES = 4
private const val COUNTER_THRESHOLD = 0.8f

@Immutable
data class ComposerBarContent(
    val draft: String,
    val placeholder: String,
    val author: AvatarIdentity?,
    val maxLength: Int,
    val canSend: Boolean = false,
    val sending: Boolean = false,
    val quickEmoji: Boolean = true,
    /** The quick row comes and goes with the keyboard, growing and shrinking with it rather than at once. */
    val quickEmojiWithKeyboard: Boolean = false,
    val caret: Int = draft.length,
    /** The reader's emoji, whose most used fill the quick row. */
    val palette: ReactionPalette = ReactionPalette(),
    val maxLines: Int = DRAFT_MAX_LINES,
    val mentionButton: Boolean = true,
    val sendLabel: String = "Publier",
    val editing: Boolean = false,
)

@Immutable
data class ComposerBarActions(
    val onDraftChange: (String, Int) -> Unit,
    val onSend: () -> Unit,
    val onGif: (() -> Unit)? = null,
    val accessory: (@Composable () -> Unit)? = null,
    val leading: (@Composable () -> Unit)? = null,
)

internal fun TextFieldValue.insertAtSelection(text: String, limit: Int): TextFieldValue? {
    val start = selection.min
    val add = if (text == "@" && start > 0 && !this.text[start - 1].isWhitespace()) " @" else text
    val updated = this.text.replaceRange(start, selection.max, add)

    return if (updated.length <= limit) TextFieldValue(updated, TextRange(start + add.length)) else null
}

@Composable
fun ComposerBar(content: ComposerBarContent, actions: ComposerBarActions, focusRequester: FocusRequester,
    modifier: Modifier = Modifier) {
    val field = rememberDraftFieldState(content.draft, content.caret)
    val edit = { value: TextFieldValue ->
        if (value.text.length <= content.maxLength && value != field.value) {
            field.edit(value)
            actions.onDraftChange(value.text, if (value.selection.collapsed) value.selection.start else -1)
        }
    }

    val insert: (String) -> Unit = { text ->
        field.value.insertAtSelection(text, content.maxLength)?.let(edit)
        focusRequester.requestFocus()
    }

    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
            actions.leading?.invoke()
            content.author?.let { UserAvatar(it, NrSize.iconState) }
            DraftField(content, field, edit, Modifier.weight(1f).focusRequester(focusRequester))
            SendButton(content, actions.onSend)
        }

        ComposerTools(content, actions, insert)
        DraftCounter(content)
    }
}

/** The row under the field: the mention and GIF buttons, the accessory and the quick emoji, absent without any. */
@Composable
private fun ComposerTools(content: ComposerBarContent, actions: ComposerBarActions, insert: (String) -> Unit) {
    val affordances = content.mentionButton || actions.onGif != null
    val opening = rememberKeyboardOpening()
    val reveal = if (content.quickEmojiWithKeyboard) Modifier.revealedBy(opening) else Modifier

    if (affordances || actions.accessory != null || content.quickEmoji) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            val mention: () -> Unit = { insert("@") }
            FieldAffordances(onMention = mention.takeIf { content.mentionButton }, onGif = actions.onGif)
            actions.accessory?.invoke()

            if (content.quickEmoji) QuickEmojiRow(content.palette, { insert(it) }, Modifier.weight(1f).then(reveal))
        }
    }
}

/** The length of the draft against its limit, shown once the draft nears it. */
@Composable
private fun ColumnScope.DraftCounter(content: ComposerBarContent) {
    if (content.draft.length >= content.maxLength * COUNTER_THRESHOLD) {
        NrText(NrTextRole.Meta, "${content.draft.length} / ${content.maxLength}", Modifier.align(Alignment.End))
    }
}

@Composable
private fun DraftField(content: ComposerBarContent, field: DraftFieldState, edit: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = field.value, onValueChange = edit, maxLines = content.maxLines, enabled = !content.sending,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier = modifier.semantics { contentDescription = content.placeholder }
            .background(colors.surface, NrShape.large).border(NrLayout.hairline, colors.outline, NrShape.large)
            .heightIn(min = NrSize.touch).padding(horizontal = NrSpace.md, vertical = NrSpace.sm),
        decorationBox = { input ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (field.value.text.isEmpty()) NrText(NrTextRole.Secondary, content.placeholder)
                input()
            }
        },
    )
}
