package com.novelrealm.mobile.feature.messages.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.EventKind
import com.novelrealm.client.model.MessagingStreamResponse
import com.novelrealm.client.model.UnreadResponse
import com.novelrealm.mobile.core.data.messages.ConversationRepository
import com.novelrealm.mobile.core.data.messages.Mailbox
import com.novelrealm.mobile.core.data.messages.MessagingLiveRepository
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.noticequeue.DeferredCommits
import com.novelrealm.mobile.core.ui.noticequeue.PendingCommit
import com.novelrealm.mobile.core.ui.noticequeue.keys
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.messages.chrome.wording
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A conversation leaving the lists: deleted for the viewer, or a request refused. */
internal data class ConversationRemoval(val conversationId: Long, val refuse: Boolean)

internal data class MessageSessionUiState(
    val unread: UnreadResponse = NO_UNREAD,
    val removals: List<PendingCommit<ConversationRemoval>> = emptyList(),
    val notes: List<NrNotice> = emptyList(),
) {
    val removed: Set<Long> get() = removals.keys().mapTo(mutableSetOf()) { it.conversationId }

    /** The snackbars of the lists: the removals with their « Annuler », then the plain notes. */
    val notices: List<NrNotice> get() = removals.map { pending ->
        val message = if (pending.key.refuse) R.string.messages_entry_request_declined_message
        else R.string.messages_entry_conversation_deleted_message
        NrNotice(pending.notice.id, UiText.Resource(message), UiText.Resource(R.string.common_undo))
    } + notes
}

internal val NO_UNREAD = UnreadResponse(archivedCount = 0, requestCount = 0, requestUnreadCount = 0,
    unreadConversationCount = 0, unreadCount = 0)

internal sealed interface MessageSessionAction {
    data object Start : MessageSessionAction
    data object Stop : MessageSessionAction
    data class Remove(val removal: ConversationRemoval) : MessageSessionAction
    data class Resolve(val id: String, val result: NrNoticeResult) : MessageSessionAction

    /** A note for the lists from a screen that is closing, such as « Vous avez bloqué Margaux. ». */
    data class Note(val message: UiText) : MessageSessionAction
}

/** Lives as long as the activity: the unread counts, deliveries, and the removals waiting for their snackbar. */
internal class MessageSessionViewModel(
    private val liveRepository: MessagingLiveRepository,
    private val conversationRepository: ConversationRepository,
) : ViewModel() {
    private val state = MutableStateFlow(MessageSessionUiState())
    val uiState: StateFlow<MessageSessionUiState> = state
    private val removals = DeferredCommits<ConversationRemoval>(viewModelScope) { pending ->
        state.update { it.copy(removals = pending) }
    }

    private var job: Job? = null

    fun onAction(action: MessageSessionAction) {
        when (action) {
            MessageSessionAction.Start -> if (job?.isActive != true) job = viewModelScope.launch {
                refreshUnread()
                liveRepository.events.collect(::receive)
            }
            MessageSessionAction.Stop -> {
                job?.cancel()
                removals.commitAll()
            }
            is MessageSessionAction.Remove -> remove(action.removal)
            is MessageSessionAction.Resolve -> {
                removals.resolve(action.id, action.result == NrNoticeResult.Performed)
                state.update { it.copy(notes = it.notes.filterNot { note -> note.id == action.id }) }
            }
            is MessageSessionAction.Note -> state.update {
                it.copy(notes = it.notes + NrNotice(UUID.randomUUID().toString(), action.message))
            }
        }
    }

    private fun remove(removal: ConversationRemoval) {
        removals.stage(removal, "") { commit(removal) }
    }

    /** Sends a removal whose snackbar ended; a refusal from the server says so instead of failing in silence. */
    private suspend fun commit(removal: ConversationRemoval) {
        val result = if (removal.refuse) conversationRepository.decide(removal.conversationId, false)
            else conversationRepository.delete(removal.conversationId)

        if (result is ApiResult.Error) onAction(MessageSessionAction.Note(result.wording()))

        refreshUnread()
    }

    private suspend fun refreshUnread() {
        liveRepository.unread().dataOrNull()?.let { unread -> state.update { it.copy(unread = unread) } }
    }

    private suspend fun receive(event: MessagingStreamResponse) {
        if (event.kind == EventKind.TYPING) return
        refreshUnread()

        val conversationId = event.conversationId
        val messageId = event.messageId

        if (event.kind == EventKind.MESSAGE && conversationId != null && messageId != null) {
            val chat = conversationRepository.get(conversationId).dataOrNull() ?: return
            chat.lastMessage?.takeIf { it.senderId == chat.member.id }?.let {
                conversationRepository.delivered(chat.id, it.id)
            }
        }

        if (event.kind == EventKind.REFRESH && state.value.unread.unreadCount > 0) catchUpDelivery()
    }

    private suspend fun catchUpDelivery() {
        Mailbox.entries.forEach { catchUpFolder(it) }
    }

    private suspend fun catchUpFolder(folder: Mailbox) {
        var cursor: String? = null

        do {
            val page = conversationRepository.list(folder, cursor = cursor).dataOrNull() ?: break

            for (chat in page.items) {
                chat.lastMessage?.takeIf { chat.unreadCount > 0 && it.senderId == chat.member.id }?.let {
                    conversationRepository.delivered(chat.id, it.id)
                }
            }

            cursor = page.nextCursor
        } while (cursor != null)
    }

    companion object {
        val Factory = viewModelFactory { initializer {
            val container = appContainer()
            MessageSessionViewModel(container.messagingLiveRepository, container.conversationRepository)
        } }
    }
}
