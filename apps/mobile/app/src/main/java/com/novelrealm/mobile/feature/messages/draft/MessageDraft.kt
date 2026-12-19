package com.novelrealm.mobile.feature.messages.draft

import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.DirectMessageRequest
import com.novelrealm.client.model.DirectMessageResponse
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.MentionResponse
import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.MessagePostResponse
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.client.model.ReplyResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isTransient
import com.novelrealm.mobile.core.ui.mention.findMentionSpans
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.Serializable

internal const val MESSAGE_LIMIT = 2000
internal const val MENTION_LIMIT = 5

@Serializable
internal data class MessageDraft(
    val text: String = "",
    val kind: MessageKind = MessageKind.TEXT,
    val gif: GifResponse? = null,
    val share: MessageShareResponse? = null,
    val post: MessagePostResponse? = null,
    val reply: ReplyResponse? = null,
    val editingId: Long? = null,
    val mentions: List<DirectMemberResponse> = emptyList(),
) {
    val valid get() = (kind != MessageKind.TEXT || text.isNotBlank()) && text.codePointCount(0,
        text.length) <= MESSAGE_LIMIT
    val attached get() = kind != MessageKind.TEXT
    val mentionedIds get() = findMentionSpans(text, mentions.map { MentionResponse(it.pseudo, it.pseudo, it.id) })
        .map { it.userId }.distinct()

    /** The messages this draft sends: an attachment with text goes as the card, then the text. */
    fun split(): List<MessageDraft> {
        if (!attached || text.isBlank()) return listOf(if (attached) copy(text = "", mentions = emptyList()) else this)

        return listOf(copy(text = "", mentions = emptyList()), MessageDraft(text = text, mentions = mentions))
    }

    /** « × » drops the reply, then the attachment; leaving an edit brings back the draft it replaced, [stash]. */
    fun cancelled(stash: MessageDraft?): MessageDraft = when {
        editingId != null -> stash ?: MessageDraft()
        reply != null -> copy(reply = null)
        else -> MessageDraft(text = text, mentions = mentions)
    }

    fun withoutProfile(member: DirectMemberResponse): MessageDraft = copy(
        mentions = mentions.filterNot { it.id == member.id },
        post = post?.let { if (it.author?.id == member.id) it.copy(author = member) else it },
    )

    fun withTextLimit(): MessageDraft {
        if (text.codePointCount(0, text.length) <= MESSAGE_LIMIT) return this

        return copy(text = text.take(text.offsetByCodePoints(0, MESSAGE_LIMIT)))
    }

    fun request(clientId: UUID): DirectMessageRequest {
        val objectId = when (kind) {
            MessageKind.NOVEL -> share?.novelId
            MessageKind.CHAPTER -> share?.chapterId
            MessageKind.QUOTE -> share?.quoteId
            MessageKind.POST -> post?.postId
            else -> null
        }

        return DirectMessageRequest(clientId, kind, gifUrl = gif?.url, gifPreviewUrl = gif?.previewUrl,
            gifId = gif?.id?.takeIf { it.isNotBlank() }, gifWidth = gif?.width, gifHeight = gif?.height,
            mentionedUserIds = mentionedIds.takeIf { kind == MessageKind.TEXT && it.isNotEmpty() },
            objectId = objectId, replyToId = reply?.id, text = text.trim().takeIf { kind == MessageKind.TEXT })
    }
}

@Serializable
internal data class PendingMessage(val key: String, val draft: MessageDraft, val time: String,
    val failed: Boolean = false, val waiting: Boolean = false) {
    val clientId: UUID get() = UUID.fromString(key)

    /**
     * After a failed send: a failure for now, the network missing or the server failing, leaves the message waiting to
     * go again on its own; a refusal for good fails it, until « Réessayer ».
     */
    fun afterError(error: ApiResult.Error): PendingMessage = if (error.isTransient) copy(waiting = true, failed = false)
        else copy(failed = true, waiting = false)

    fun sending(): PendingMessage = copy(failed = false, waiting = false)

    fun bubble(chatId: Long, senderId: Long) = DirectMessageResponse(clientId, chatId, time, editedAt = null,
        gifUrl = draft.gif?.url, gifPreviewUrl = draft.gif?.previewUrl, gifId = draft.gif?.id,
        gifWidth = draft.gif?.width, gifHeight = draft.gif?.height, id = 0, kind = draft.kind,
        mentions = draft.mentions, reactions = emptyList(), removed = false, reply = draft.reply, senderId = senderId,
        share = draft.share, post = draft.post, status = null, text = draft.text)

    companion object {
        fun from(draft: MessageDraft, at: Instant = Instant.now()) =
            PendingMessage(UUID.randomUUID().toString(), draft, at.toString())
    }
}
