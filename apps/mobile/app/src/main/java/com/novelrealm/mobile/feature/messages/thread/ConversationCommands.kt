package com.novelrealm.mobile.feature.messages.thread

import com.novelrealm.client.model.ReactionResponse
import com.novelrealm.mobile.core.data.messages.MessageDirectoryRepository
import com.novelrealm.mobile.core.data.messages.MessageRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.messages.chrome.DeferredRemoval
import com.novelrealm.mobile.feature.messages.chrome.defer
import com.novelrealm.mobile.feature.messages.chrome.resolve
import com.novelrealm.mobile.feature.messages.chrome.wording
import com.novelrealm.mobile.feature.messages.conversation.ConversationAction
import com.novelrealm.mobile.feature.messages.conversation.ConversationExit
import com.novelrealm.mobile.feature.messages.conversation.ConversationNotice
import com.novelrealm.mobile.feature.messages.conversation.MessageRemoval
import com.novelrealm.mobile.feature.messages.conversation.withdrawn
import com.novelrealm.mobile.feature.messages.info.ReportStep

/** What a long press, a sheet or a snackbar does to the messages and to the member. */
internal class ConversationCommands(private val updates: ConversationUpdates,
    private val messages: MessageRepository, private val directory: MessageDirectoryRepository) {
    suspend fun run(action: ConversationAction) {
        val chat = updates.snapshot().chat ?: return

        when (action) {
            ConversationAction.Block -> block(chat.member.id, chat.member.pseudo)
            is ConversationAction.Remove -> defer(MessageRemoval(action.id, action.everyone))
            is ConversationAction.React -> react(action)
            is ConversationAction.Copied -> updates.notify(ConversationNotice("Message copié"))
            is ConversationAction.OpenReport -> updates.submit { it.copy(reportStep = ReportStep(action.messageId)) }
            ConversationAction.DismissReport -> updates.submit { it.copy(reportStep = null) }
            is ConversationAction.Report -> report(chat.id, action.reason)
            is ConversationAction.Reveal -> complete(messages.get(chat.id, action.id, true)) { resolved ->
                updates.submit { current -> current.copy(
                    messages = current.messages.map { if (it.id == resolved.id) resolved else it },
                    revealed = current.revealed + resolved.id) }
            }
            is ConversationAction.Anchor -> anchor(chat.id, action.id)
            is ConversationAction.ResolveNotice -> resolve(chat.id, action)
            else -> Unit
        }
    }

    /** Opens the passage a quote comes from, or says it is gone. */
    private suspend fun anchor(chatId: Long, messageId: Long) {
        val result = messages.anchor(chatId, messageId, messageId in updates.snapshot().revealed)

        complete(result) { anchor ->
            updates.submit { it.copy(anchor = anchor.takeIf { found -> found.alive }) }

            if (!anchor.alive) updates.notify(ConversationNotice("Passage indisponible"))
        }
    }

    private suspend fun block(memberId: Long, pseudo: String) {
        updates.submit { it.copy(blocking = true) }
        complete(directory.block(memberId)) {
            updates.submit { state -> state.copy(exit = ConversationExit(note = "Vous avez bloqué $pseudo.")) }
        }

        updates.submit { it.copy(blocking = false) }
    }

    /** One reaction per member: the same emoji again takes it back, another replaces it. */
    private suspend fun react(action: ConversationAction.React) {
        val state = updates.snapshot()
        val chat = state.chat ?: return
        val mine = action.message.reactions.firstOrNull { it.userId != chat.member.id }
        val emoji = action.emoji.takeUnless { it == mine?.emoji }
        val me = state.author?.id
        val reactions = action.message.reactions.filter { it.userId == chat.member.id } +
            listOfNotNull(emoji?.let { ReactionResponse(it, me ?: 0) })

        updates.submit { current -> current.copy(messages = current.messages.map {
            if (it.id == action.message.id) it.copy(reactions = reactions) else it
        }) }

        complete(messages.react(chat.id, action.message.id, emoji)) {}
    }

    private fun defer(removal: MessageRemoval) {
        val message = if (removal.everyone) "Message retiré" else "Message supprimé"
        val outcome = updates.snapshot().removals.defer(DeferredRemoval(removal, message))

        updates.submit { it.copy(removals = outcome.pending, revealedTime = null) }
    }

    private suspend fun resolve(chatId: Long, action: ConversationAction.ResolveNotice) {
        val outcome = updates.snapshot().removals.resolve(action.id, action.result)

        updates.submit { state ->
            state.copy(removals = outcome.pending, notices = state.notices.filterNot { it.id == action.id })
        }

        outcome.commit?.let { commit(chatId, it) }
    }

    /** Sends every removal still waiting for its snackbar, when the screen leaves. */
    suspend fun commitAll() {
        val chatId = updates.snapshot().chat?.id ?: return
        val pending = updates.snapshot().removals

        updates.submit { it.copy(removals = emptyList()) }
        pending.forEach { commit(chatId, it.target) }
    }

    private suspend fun commit(chatId: Long, removal: MessageRemoval) {
        applyRemoval(removal)
        complete(messages.remove(chatId, removal.messageId, removal.everyone)) {}
    }

    private fun applyRemoval(removal: MessageRemoval) = updates.submit { state ->
        val rows = if (removal.everyone) state.messages.map { if (it.id == removal.messageId) it.withdrawn() else it }
        else state.messages.filterNot { it.id == removal.messageId }

        state.copy(messages = rows, revealed = state.revealed - removal.messageId)
    }

    private suspend fun report(chatId: Long, reason: String) {
        val step = updates.snapshot().reportStep ?: return

        if (step.sending != null) return

        updates.submit { it.copy(reportStep = step.copy(sending = reason, failed = false)) }

        val sent = messages.report(chatId, step.messageId, reason) is ApiResult.Success
        updates.submit { state ->
            state.copy(reportStep = state.reportStep?.copy(sending = null, sent = sent, failed = !sent))
        }
    }

    private inline fun <T> complete(result: ApiResult<T>, success: (T) -> Unit) {
        when (result) {
            is ApiResult.Success -> success(result.data)
            is ApiResult.Error -> updates.notify(ConversationNotice(result.wording()))
        }
    }
}
