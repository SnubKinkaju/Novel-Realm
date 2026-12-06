package com.novelrealm.mobile.feature.messages.draft

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.DirectMessageResponse
import com.novelrealm.client.model.EditRequest
import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.ReplyResponse
import com.novelrealm.mobile.core.data.messages.MessageRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.mention.applyMention
import com.novelrealm.mobile.feature.messages.chrome.wording
import com.novelrealm.mobile.feature.messages.conversation.ConversationAction
import com.novelrealm.mobile.feature.messages.conversation.ConversationNotice
import com.novelrealm.mobile.feature.messages.preview.preview
import com.novelrealm.mobile.feature.messages.thread.ConversationUpdates
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The draft and the messages on their way, kept across process death; a send without network waits for it. */
internal class ConversationOutbox(private val updates: ConversationUpdates,
    private val repository: MessageRepository, private val saved: SavedStateHandle) {
    private val posting = Mutex()

    init {
        val restored = saved.get<String>("outbox")?.let { Json.decodeFromString<List<PendingMessage>>(it) }.orEmpty()
        val draft = saved.get<String>("draft")?.let { Json.decodeFromString<MessageDraft>(it) } ?: MessageDraft()
        updates.submit { it.copy(draft = draft, pending = restored.map { row -> row.copy(waiting = !row.failed) }) }
    }

    fun compose(action: ConversationAction) {
        val state = updates.snapshot()
        val draft = state.draft
        val next = when (action) {
            is ConversationAction.Text -> draft.copy(text = action.value)
            is ConversationAction.Reply -> draft.copy(reply = action.message.replyPreview(), editingId = null)
            is ConversationAction.Edit -> {
                updates.submit { it.copy(stash = it.stash ?: draft) }
                MessageDraft(text = action.message.text.orEmpty(), editingId = action.message.id,
                    mentions = action.message.mentions)
            }
            is ConversationAction.Gif -> draft.copy(kind = MessageKind.GIF,
                gif = action.gif, share = null)
            is ConversationAction.Share -> draft.copy(kind = action.kind, share = action.card, gif = null)
            is ConversationAction.Mention -> draft.copy(text = applyMention(draft.text, action.member.pseudo),
                mentions = (draft.mentions + action.member).distinctBy { it.id }.take(MENTION_LIMIT))
            ConversationAction.CancelContext -> draft.cancelled(state.stash)
            else -> return
        }

        if (action is ConversationAction.CancelContext && draft.editingId != null) {
            updates.submit { it.copy(stash = null) }
        }

        setDraft(next)

        if (action is ConversationAction.Reply) updates.submit { it.copy(focusField = true) }
    }

    fun clearAttachment() = setDraft(updates.snapshot().draft.let { MessageDraft(text = it.text,
        mentions = it.mentions, reply = it.reply) })

    suspend fun send() {
        val current = updates.snapshot()
        val id = current.chat?.id ?: return
        val draft = current.draft

        when {
            !current.canWrite || !draft.valid || current.busy -> Unit
            current.firstRequest && draft.split().size > 1 ->
                updates.notify(ConversationNotice("Une demande tient en un message : envoyez la carte ou le texte."))
            draft.editingId != null -> edit(id, draft, draft.editingId)
            else -> sendNew(id, draft)
        }
    }

    private suspend fun sendNew(id: Long, draft: MessageDraft) {
        val now = Instant.now()
        val entries = draft.split().mapIndexed { index, part ->
            PendingMessage.from(part, now.plusMillis(index.toLong()))
        }

        setDraft(MessageDraft())
        updates.submit { it.copy(pending = it.pending + entries) }
        persist()
        entries.forEach { post(id, it) }
    }

    suspend fun retry(key: UUID) {
        val entry = updates.snapshot().pending.find { it.clientId == key && (it.failed || it.waiting) } ?: return
        val id = updates.snapshot().chat?.id ?: return

        post(id, entry)
    }

    /** The network is back: every waiting message goes again, oldest first, with its own client id. */
    suspend fun online() {
        val id = updates.snapshot().chat?.id ?: return

        updates.snapshot().pending.filter { it.waiting }.sortedBy { it.time }.forEach { entry ->
            if (updates.snapshot().pending.any { it.key == entry.key && it.waiting }) post(id, entry)
        }
    }

    private suspend fun post(id: Long, entry: PendingMessage) = posting.withLock {
        updates.mark(entry.key) { it.sending() }

        when (val result = repository.send(id, entry.draft.request(entry.clientId))) {
            is ApiResult.Success -> updates.submit { current ->
                current.copy(pending = current.pending.filterNot { it.key == entry.key },
                    messages = (current.messages + result.data).distinctBy { it.id }.sortedBy { it.id })
            }
            is ApiResult.Error -> {
                updates.mark(entry.key) { it.afterError(result.code) }

                if (result.code == HTTP_FORBIDDEN) updates.submit { it.copy(refused = true) }
                else if (result.code != null) updates.notify(ConversationNotice(result.wording()))
            }
        }

        persist()
    }

    private suspend fun edit(id: Long, draft: MessageDraft, messageId: Long) {
        updates.submit { it.copy(busy = true) }

        when (val result = repository.edit(id, messageId, EditRequest(draft.text.trim(), draft.mentionedIds))) {
            is ApiResult.Success -> {
                updates.submit { current ->
                    current.copy(messages = current.messages.map { if (it.id == messageId) result.data else it })
                }

                if (updates.snapshot().draft == draft) setDraft(updates.snapshot().stash ?: MessageDraft())
                updates.submit { it.copy(stash = null) }
            }
            is ApiResult.Error -> updates.notify(ConversationNotice(result.wording()))
        }

        updates.submit { it.copy(busy = false) }
    }

    fun reconcile() {
        val keys = updates.snapshot().messages.mapNotNull { it.clientId?.toString() }.toSet()
        updates.submit { it.copy(pending = it.pending.filterNot { row -> row.key in keys }) }
        persist()
    }

    private fun setDraft(draft: MessageDraft) {
        val accepted = draft.withTextLimit()
        saved["draft"] = Json.encodeToString(accepted)
        updates.submit { it.copy(draft = accepted) }

        if (accepted != draft) updates.notify(ConversationNotice("2 000 caractères maximum"))
    }

    private fun persist() { saved["outbox"] = Json.encodeToString(updates.snapshot().pending) }
}

private fun DirectMessageResponse.replyPreview() = ReplyResponse(preview(), id, kind, removed, senderId)

private fun ConversationUpdates.mark(key: String, change: (PendingMessage) -> PendingMessage) = submit { current ->
    current.copy(pending = current.pending.map { if (it.key == key) change(it) else it })
}
