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
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.messages.chrome.DeferredRemoval
import com.novelrealm.mobile.feature.messages.chrome.defer
import com.novelrealm.mobile.feature.messages.chrome.resolve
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
    val removals: List<DeferredRemoval<ConversationRemoval>> = emptyList(),
    val notes: List<NrNotice> = emptyList(),
) {
    val removed: Set<Long> get() = removals.mapTo(mutableSetOf()) { it.target.conversationId }

    /** The snackbars of the lists: the removals with their « Annuler », then the plain notes. */
    val notices: List<NrNotice> get() = removals.map { it.notice } + notes
}

internal val NO_UNREAD = UnreadResponse(archivedCount = 0, requestCount = 0, requestUnreadCount = 0,
    unreadConversationCount = 0, unreadCount = 0)

internal sealed interface MessageSessionAction {
    data object Start : MessageSessionAction
    data object Stop : MessageSessionAction
    data class Remove(val removal: ConversationRemoval) : MessageSessionAction
    data class Resolve(val id: String, val result: NrNoticeResult) : MessageSessionAction

    /** A note for the lists from a screen that is closing, such as « Vous avez bloqué Margaux. ». */
    data class Note(val message: String) : MessageSessionAction
}

/** Lives as long as the activity: the unread counts, deliveries, and the removals waiting for their snackbar. */
internal class MessageSessionViewModel(
    private val liveRepository: MessagingLiveRepository,
    private val conversationRepository: ConversationRepository,
) : ViewModel() {
    private val state = MutableStateFlow(MessageSessionUiState())
    val uiState: StateFlow<MessageSessionUiState> = state
    private var job: Job? = null

    fun onAction(action: MessageSessionAction) {
        when (action) {
            MessageSessionAction.Start -> if (job?.isActive != true) job = viewModelScope.launch {
                refreshUnread()
                liveRepository.events.collect(::receive)
            }
            MessageSessionAction.Stop -> {
                job?.cancel()
                commitAll()
            }
            is MessageSessionAction.Remove -> remove(action.removal)
            is MessageSessionAction.Resolve -> {
                val outcome = state.value.removals.resolve(action.id, action.result)
                state.update {
                    it.copy(removals = outcome.pending, notes = it.notes.filterNot { note -> note.id == action.id })
                }

                outcome.commit?.let(::commit)
            }
            is MessageSessionAction.Note -> state.update {
                it.copy(notes = it.notes + NrNotice(UUID.randomUUID().toString(), action.message))
            }
        }
    }

    private fun remove(removal: ConversationRemoval) {
        val message = if (removal.refuse) "Demande refusée" else "Conversation supprimée"
        val outcome = state.value.removals.defer(DeferredRemoval(removal, message))

        state.update { it.copy(removals = outcome.pending) }
        outcome.commit?.let(::commit)
    }

    private fun commitAll() {
        val pending = state.value.removals

        state.update { it.copy(removals = emptyList()) }
        pending.forEach { commit(it.target) }
    }

    /** Sends a removal whose snackbar ended; a refusal from the server says so instead of failing in silence. */
    private fun commit(removal: ConversationRemoval) {
        viewModelScope.launch {
            val result = if (removal.refuse) conversationRepository.decide(removal.conversationId, false)
                else conversationRepository.delete(removal.conversationId)

            if (result is ApiResult.Error) onAction(MessageSessionAction.Note(result.wording()))

            refreshUnread()
        }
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
