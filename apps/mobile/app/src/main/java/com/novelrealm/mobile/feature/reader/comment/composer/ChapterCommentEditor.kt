package com.novelrealm.mobile.feature.reader.comment.composer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.mobile.core.designsystem.sheet.AdaptiveSheet
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.ui.composer.AttachedGifPreview
import com.novelrealm.mobile.core.ui.composer.ComposerContextBar
import com.novelrealm.mobile.core.ui.composer.ComposerContextContent
import com.novelrealm.mobile.core.ui.discussion.DiscussionError
import com.novelrealm.mobile.core.ui.mentionpicker.MentionSuggestions
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsAction
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsUiState
import com.novelrealm.mobile.feature.reader.comment.discussion.ComposerTarget
import com.novelrealm.mobile.feature.reader.gif.picker.GifPickerPanel

private const val ACCESSORY_HEIGHT = 0.34f

/**
 * The composer of the chapter discussion, in a sheet over the page like the one of a passage: the sheet sits on the
 * keyboard, so the field, what it answers and its tools stay in view wherever the discussion was scrolled. The GIF
 * picker opens in a sheet of its own over it.
 */
@Composable
internal fun ChapterComposerSheet(uiState: ChapterCommentsUiState, onAction: (ChapterCommentsAction) -> Unit) {
    AdaptiveSheet(onDismissRequest = { onAction(ChapterCommentsAction.CloseComposer) },
        enableImplicitDismiss = !uiState.isSending) {
        BackHandler(!uiState.isSending) { onAction(uiState.backAction()) }

        BoxWithConstraints(Modifier.fillMaxWidth().semantics { paneTitle = composerTitle(uiState.target) }) {
            ChapterCommentEditor(uiState, onAction, accessoriesHeight = maxHeight * ACCESSORY_HEIGHT)
        }

        GifPickerPanel(uiState.gifPickerOpen, onPick = { onAction(ChapterCommentsAction.AttachGif(it)) },
            onClose = { onAction(ChapterCommentsAction.CloseGifPicker) })
    }
}

@Composable
private fun ChapterCommentEditor(uiState: ChapterCommentsUiState, onAction: (ChapterCommentsAction) -> Unit,
    accessoriesHeight: Dp) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(uiState.target, uiState.gifPickerOpen) { if (!uiState.gifPickerOpen) focus.requestFocus() }

    Column(Modifier.fillMaxWidth().padding(horizontal = NrSpace.md, vertical = NrSpace.sm)) {
        Column(Modifier.heightIn(max = accessoriesHeight).verticalScroll(rememberScrollState())) {
            uiState.sendError?.let { DiscussionError(it) }
            composerContext(uiState.target, uiState.replySnippet())?.let {
                ComposerContextBar(it, onCancel = { onAction(ChapterCommentsAction.CloseComposer) })
            }

            uiState.attachedGif?.let {
                AttachedGifPreview(it, onRemove = { onAction(ChapterCommentsAction.RemoveGif) })
            }

            MentionSuggestions(uiState.mentions, onPick = { onAction(ChapterCommentsAction.PickMention(it)) },
                onDismiss = { onAction(ChapterCommentsAction.DismissMentions) })
        }

        ComposerInputRow(uiState, onAction, focus)
    }
}

private fun ChapterCommentsUiState.backAction(): ChapterCommentsAction = when {
    gifPickerOpen -> ChapterCommentsAction.CloseGifPicker
    mentions.isOpen -> ChapterCommentsAction.DismissMentions
    else -> ChapterCommentsAction.CloseComposer
}

internal fun composerTitle(target: ComposerTarget): String = when (target) {
    ComposerTarget.NewThread -> "Ajouter un commentaire"
    is ComposerTarget.Reply -> target.toPseudo?.let { "Réponse à $it" } ?: "Réponse au fil"
    is ComposerTarget.Edit -> "Modifier le commentaire"
}

internal fun composerPlaceholder(target: ComposerTarget): String = when (target) {
    ComposerTarget.NewThread -> "${composerTitle(target)}…"
    is ComposerTarget.Reply -> "Écrire une réponse…"
    is ComposerTarget.Edit -> "Modifier le commentaire…"
}

internal fun composerContext(target: ComposerTarget, replySnippet: String? = null): ComposerContextContent? =
    when (target) {
        ComposerTarget.NewThread -> null
        is ComposerTarget.Reply -> ComposerContextContent(Icons.AutoMirrored.Filled.Reply, composerTitle(target),
            replySnippet)
        is ComposerTarget.Edit -> ComposerContextContent(Icons.Outlined.Edit, composerTitle(target))
    }

/** The message a reply answers, as the sheet recalls it under its title; null outside a reply. */
internal fun ChapterCommentsUiState.replySnippet(): String? {
    val reply = target as? ComposerTarget.Reply ?: return null
    val answered = threads.flatMap { listOf(it) + it.replies }.firstOrNull { it.id == reply.toCommentId }

    return answered?.snippet()
}

private fun ChapterCommentResponse.snippet(): String? = when {
    deleted -> null
    !body.isNullOrBlank() -> body
    gifUrl != null -> "GIF"
    else -> null
}
