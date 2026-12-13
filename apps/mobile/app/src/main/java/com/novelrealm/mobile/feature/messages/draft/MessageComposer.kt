package com.novelrealm.mobile.feature.messages.draft

import androidx.compose.foundation.background
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity
import com.novelrealm.mobile.core.designsystem.button.NrCompactControl
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.composer.ComposerBar
import com.novelrealm.mobile.core.ui.composer.ComposerBarActions
import com.novelrealm.mobile.core.ui.composer.ComposerBarContent
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import com.novelrealm.mobile.core.ui.mention.activeMentionQuery
import com.novelrealm.mobile.feature.messages.conversation.ConversationAction
import com.novelrealm.mobile.feature.messages.conversation.ConversationUiState
import com.novelrealm.mobile.feature.messages.people.MentionLookup
import com.novelrealm.mobile.feature.messages.people.MessageMentionsPanel

private const val COMPOSER_LINES = 6
private val AccentBar = 3.dp
private val StripShape = RoundedCornerShape(topStart = NrSpace.md + NrSpace.hair, topEnd = NrSpace.md + NrSpace.hair)

/** The field of a conversation: the strip of a reply or an edit, the attachment, the suggestions, then the bar. */
@Composable
internal fun MessageComposer(state: ConversationUiState, events: ComposerEvents, focus: FocusRequester,
    palette: ReactionPalette) {
    val chat = state.chat ?: return
    val draft = state.draft
    var focused by remember { mutableStateOf(false) }
    val editing = draft.editingId != null
    val query = activeMentionQuery(draft.text)?.takeIf { it.isNotEmpty() }

    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
        .padding(horizontal = NrSpace.sm, vertical = NrSpace.sm)) {
        DraftContext(state, events)
        AttachmentPreview(draft, { events.send(ConversationAction.ClearAttachment) },
            Modifier.padding(horizontal = NrSpace.sm, vertical = NrSpace.xs))

        if (state.canWrite) {
            MessageMentionsPanel(MentionLookup(query, chat.member), { events.send(ConversationAction.Mention(it)) })
        }

        val content = ComposerBarContent(draft.text,
            stringResource(com.novelrealm.mobile.R.string.messages_compose_message_hint), null, MESSAGE_LIMIT,
            canSend = draft.valid && !state.busy, sending = state.busy, quickEmoji = focused,
            quickEmojiWithKeyboard = true, palette = palette, maxLines = COMPOSER_LINES, mentionButton = false,
            sendLabel = stringResource(if (editing) com.novelrealm.mobile.R.string.messages_compose_save_label
                else com.novelrealm.mobile.R.string.messages_send_label), editing = editing)
        val actions = ComposerBarActions({ text, _ -> events.send(ConversationAction.Text(text)) },
            { events.send(ConversationAction.Send) }, leading = {
                AttachButton(!editing, events.attach)
            })

        ComposerBar(content, actions, focus, Modifier.onFocusChanged { focused = it.hasFocus })
    }
}

/** What the draft answers or edits, over the field: what it is in the accent, one line of it, and a cross. */
private data class DraftContextLine(val title: String, val excerpt: String?)

@Composable
private fun DraftContext(state: ConversationUiState, events: ComposerEvents) {
    val draft = state.draft
    val reply = draft.reply
    val peer = state.chat?.member
    val context = when {
        draft.editingId != null -> DraftContextLine(
            stringResource(com.novelrealm.mobile.R.string.messages_compose_editing), null)
        reply != null -> {
            val title = if (reply.senderId == peer?.id) {
                stringResource(com.novelrealm.mobile.R.string.messages_compose_reply_to, peer.pseudo)
            } else stringResource(com.novelrealm.mobile.R.string.messages_compose_reply_to_you)

            val excerpt = if (reply.removed) {
                stringResource(com.novelrealm.mobile.R.string.messages_bubble_removed_message)
            } else reply.excerpt

            DraftContextLine(title, excerpt)
        }
        else -> null
    }

    if (context != null) ContextStrip(context) { events.send(ConversationAction.CancelContext) }
}

/** As Instagram shows a reply in the making: an accent bar, the title in the accent, one line, the cross. */
@Composable
private fun ContextStrip(context: DraftContextLine, cancel: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // The light raised surface is as white as the page under it: the light theme raises on the subtle grey.
    val fill = if (materialAppearance().dark) colors.surfaceContainerHigh else colors.surfaceVariant

    Row(Modifier.fillMaxWidth().padding(horizontal = NrSpace.xs).clip(StripShape).background(fill)
        .height(IntrinsicSize.Min).padding(start = NrSpace.md, top = NrSpace.sm, bottom = NrSpace.sm),
        horizontalArrangement = Arrangement.spacedBy(NrSpace.sm + NrSpace.hair),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.fillMaxHeight().width(AccentBar).clip(NrShape.pill).background(colors.primary))

        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(NrSpace.hair)) {
            Text(context.title, color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge)
            context.excerpt?.takeIf(String::isNotBlank)?.let {
                Text(it, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium)
            }
        }

        NrIconButton(NrIconButtonSpec(stringResource(com.novelrealm.mobile.R.string.common_cancel),
            Icons.Outlined.Close), cancel)
    }
}

/** The « + » of the composer, filled with the theme's accent container so it reads as the way to attach. */
@Composable
private fun AttachButton(ready: Boolean, attach: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    val attachLabel = stringResource(com.novelrealm.mobile.R.string.messages_attachment_add_description)
    Surface(attach, Modifier.semantics { contentDescription = attachLabel }
        .alpha(if (ready) 1f else Opacity.disabledInk),
        enabled = ready, shape = NrShape.circle, color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer) {
        Box(Modifier.size(NrCompactControl), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Add, null, Modifier.size(NrSize.iconInline))
        }
    }
}
