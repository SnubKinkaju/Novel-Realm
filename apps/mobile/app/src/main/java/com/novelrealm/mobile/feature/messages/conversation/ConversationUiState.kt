package com.novelrealm.mobile.feature.messages.conversation

import com.novelrealm.client.model.CommonNovelsResponse
import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.DirectMessageResponse
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.MessagingReach
import com.novelrealm.client.model.QuoteAnchorResponse
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.gif.GifFavoriteSet
import com.novelrealm.mobile.core.ui.noticequeue.PendingCommit
import com.novelrealm.mobile.feature.messages.draft.MessageDraft
import com.novelrealm.mobile.feature.messages.draft.PendingMessage
import com.novelrealm.mobile.feature.messages.info.ReportStep
import java.util.UUID

/** A message leaving the timeline: hidden for the viewer, or withdrawn for both. */
internal data class MessageRemoval(val messageId: Long, val everyone: Boolean)

/** A snackbar of the conversation, with the action its button takes back when there is one. */
internal data class ConversationNotice(val message: UiText, val undo: ConversationAction? = null,
    val actionLabel: UiText? = UiText.Resource(R.string.common_undo).takeIf { undo != null },
    val id: String = UUID.randomUUID().toString()) {
    val notice get() = NrNotice(id, message, actionLabel)
}

/** Where the conversation sends the reader away: back to the list, with a note for it when there is one. */
internal data class ConversationExit(val note: UiText? = null, val delete: Boolean = false,
    val refuse: Boolean = false)

internal data class ConversationUiState(
    val chat: DirectConversationResponse? = null,
    val messages: List<DirectMessageResponse> = emptyList(),
    val pending: List<PendingMessage> = emptyList(),
    val before: Long? = null,
    val loading: Boolean = true,
    val loadingOlder: Boolean = false,
    val olderFailed: Boolean = false,
    val error: UiText? = null,
    val draft: MessageDraft = MessageDraft(),
    val stash: MessageDraft? = null,
    val author: DirectMemberResponse? = null,
    val profile: MemberProfileResponse? = null,
    val reach: MessagingReach? = null,
    val common: CommonNovelsResponse? = null,
    val refused: Boolean = false,
    val typing: Boolean = false,
    val gifAvailable: Boolean = false,
    /** The reader's favourite GIFs, for the heart on each GIF of the conversation. */
    val gifFavorites: GifFavoriteSet = GifFavoriteSet(),
    val busy: Boolean = false,
    val exit: ConversationExit? = null,
    val anchor: QuoteAnchorResponse? = null,
    val revealed: Set<Long> = emptySet(),
    val revealedTime: Long? = null,
    val focusField: Boolean = false,
    val jumpTo: Long? = null,
    val notices: List<ConversationNotice> = emptyList(),
    val removals: List<PendingCommit<MessageRemoval>> = emptyList(),
    val reportStep: ReportStep? = null,
    val blocking: Boolean = false,
) {
    val canWrite get() = !closedToYou && chat?.status in setOf(ConversationStatus.DRAFT, ConversationStatus.ACTIVE)
    val incoming get() = chat?.status == ConversationStatus.INCOMING_REQUEST
    val outgoing get() = chat?.status == ConversationStatus.OUTGOING_REQUEST
    val firstRequest get() = reach == MessagingReach.REQUEST && chat?.status == ConversationStatus.DRAFT
    val closedToYou get() = refused || reach == MessagingReach.CLOSED && chat?.status == ConversationStatus.DRAFT
    val ready get() = chat != null && !loading

    /** The messages as the timeline shows them: the removals waiting for their snackbar already applied. */
    val visibleMessages: List<DirectMessageResponse> get() {
        val pendingRemovals = removals.associate { it.key.messageId to it.key.everyone }

        if (pendingRemovals.isEmpty()) return messages

        return messages.mapNotNull { message ->
            when (pendingRemovals[message.id]) {
                null -> message
                true -> message.withdrawn()
                false -> null
            }
        }
    }
}

internal fun DirectMessageResponse.withdrawn() = copy(removed = true, text = null, share = null, post = null,
    gifUrl = null, reply = null, reactions = emptyList(), mentions = emptyList())

/** The state once the screen acknowledged [action], which asks nothing of the server. */
internal fun ConversationUiState.settled(action: ConversationAction): ConversationUiState = when (action) {
    ConversationAction.AnchorOpened -> copy(anchor = null)
    ConversationAction.FieldFocused -> copy(focusField = false)
    ConversationAction.Jumped -> copy(jumpTo = null)
    ConversationAction.DeleteConversation -> copy(exit = ConversationExit(delete = true))
    is ConversationAction.RevealTime -> copy(revealedTime = action.id.takeUnless { it == revealedTime })
    else -> this
}
