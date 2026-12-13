package com.novelrealm.mobile.feature.reader.comment.composer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.composer.ComposerBar
import com.novelrealm.mobile.core.ui.composer.ComposerBarActions
import com.novelrealm.mobile.core.ui.composer.ComposerBarContent
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsAction
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsUiState
import com.novelrealm.mobile.feature.reader.reaction.ReactionPalettePanel

/** The longest message; it must match `ChapterComment.MAX_BODY_LENGTH` on the server, which is the one that refuses. */
internal const val MAX_COMMENT_LENGTH = 2_000

@Composable
internal fun ComposerInputRow(
    uiState: ChapterCommentsUiState,
    onAction: (ChapterCommentsAction) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    ReactionPalettePanel(content = { palette ->
        ComposerBar(
            content = ComposerBarContent(
                draft = uiState.draft,
                caret = uiState.caret,
                placeholder = composerPlaceholder(uiState.target).resolve(),
                author = AvatarIdentity(uiState.myUserId, uiState.myPseudo, uiState.myAvatarUrl),
                maxLength = MAX_COMMENT_LENGTH,
                canSend = uiState.canSend,
                sending = uiState.isSending,
                quickEmoji = !uiState.mentions.isOpen,
                palette = palette,
            ),
            actions = ComposerBarActions(
                onDraftChange = { draft, caret -> onAction(ChapterCommentsAction.ChangeDraft(draft, caret)) },
                onSend = { onAction(ChapterCommentsAction.Send) },
                onGif = { onAction(ChapterCommentsAction.OpenGifPicker) }.takeIf { uiState.canAttachGif },
            ),
            focusRequester = focusRequester,
            modifier = modifier,
        )
    })
}
