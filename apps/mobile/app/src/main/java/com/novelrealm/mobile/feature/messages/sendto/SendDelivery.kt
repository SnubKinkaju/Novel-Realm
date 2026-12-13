package com.novelrealm.mobile.feature.messages.sendto

import com.novelrealm.client.model.DirectMessageRequest
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.messages.ConversationRepository
import com.novelrealm.mobile.core.data.messages.MessageRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.error.withoutStatusText
import com.novelrealm.mobile.core.ui.sendto.SendItem
import com.novelrealm.mobile.feature.messages.draft.MessageDraft
import java.net.HttpURLConnection.HTTP_FORBIDDEN

/** The item and the note as they go to every person picked. */
internal data class SendParcel(val item: SendItem, val note: String)

/**
 * Sends the item to one person: their conversation, opened or found again, then the item, then the note as a second
 * message. Each step done is kept in the [Delivery], so a retry starts where the last try stopped.
 */
internal class SendDelivery(private val conversations: ConversationRepository,
    private val messages: MessageRepository) {
    suspend fun deliver(person: Recipient, parcel: SendParcel, withText: Boolean, from: Delivery): Delivery {
        val opened = open(person, from.copy(error = null))
        val shared = if (opened.shareSent) opened else opened.post(parcel.item.draft().request(opened.shareKey)) {
            it.copy(shareSent = true)
        }

        val text = MessageDraft(text = parcel.note).request(shared.textKey)

        return if (!withText || shared.textSent) shared else shared.post(text) { it.copy(textSent = true) }
    }

    private suspend fun open(person: Recipient, delivery: Delivery): Delivery {
        val known = delivery.conversationId ?: person.conversationId

        if (known != null) return delivery.copy(conversationId = known)

        return when (val opened = conversations.open(person.id)) {
            is ApiResult.Success -> delivery.copy(conversationId = opened.data.id)
            is ApiResult.Error -> delivery.copy(error = opened.reason())
        }
    }

    /** Sends one message of the delivery, unless an earlier step failed. */
    private suspend fun Delivery.post(request: DirectMessageRequest, done: (Delivery) -> Delivery): Delivery {
        val chat = conversationId

        if (error != null || chat == null) return this

        return when (val sent = messages.send(chat, request)) {
            is ApiResult.Success -> done(this)
            is ApiResult.Error -> copy(error = sent.reason())
        }
    }
}

private const val TOO_MANY_REQUESTS = 429

/** Short enough to sit under a name: what kept the item from this person. */
private fun ApiResult.Error.reason(): UiText = when (code) {
    null -> withoutStatusText(UiText.Resource(R.string.error_network_unreachable_message))
    HTTP_FORBIDDEN -> UiText.Resource(R.string.messages_send_closed)
    TOO_MANY_REQUESTS -> UiText.Resource(R.string.messages_feedback_too_many_requests)
    else -> UiText.Raw(message)
}
