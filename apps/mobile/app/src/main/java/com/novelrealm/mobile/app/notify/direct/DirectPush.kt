package com.novelrealm.mobile.app.notify.direct

internal data class DirectPush(val conversationId: Long, val messageId: Long, val recipientId: Long,
    val senderId: Long, val sender: String?, val preview: String?) {
    companion object {
        fun parse(data: Map<String, String>, account: Long?): DirectPush? {
            fun id(key: String) = data[key]?.toLongOrNull()?.takeIf { it > 0 }

            val conversation = id("conversationId")
            val message = id("messageId")
            val sender = id("senderId")
            val recipient = id("recipientId")?.takeIf { it == account && data["payloadType"] == "DIRECT_MESSAGE" } ?:
                return null
            return if (conversation != null && message != null && sender != null) {
                DirectPush(conversation, message, recipient, sender,
                    data["senderName"]?.takeIf(String::isNotBlank),
                    data["preview"]?.takeIf { it.isNotBlank() && it != HIDDEN_PREVIEW })
            } else null
        }
    }
}

/** The text the server sends in place of the message when the member hides previews: no preview, for the app. */
private const val HIDDEN_PREVIEW = "Nouveau message"
