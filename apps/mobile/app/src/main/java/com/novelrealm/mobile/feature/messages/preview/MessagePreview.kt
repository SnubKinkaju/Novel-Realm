package com.novelrealm.mobile.feature.messages.preview

import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.DirectMessageResponse
import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.MessagePostResponse
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity

private const val PREVIEW_LENGTH = 72
private val Blanks = Regex("\\s+")

internal fun DirectMemberResponse.avatar() = AvatarIdentity(id, pseudo, avatarUrl)

/** One line of a message: its blanks folded, cut at [PREVIEW_LENGTH] code points with an ellipsis. */
internal fun String.messageExcerpt(): String {
    val line = replace(Blanks, " ").trim()

    if (line.codePointCount(0, line.length) <= PREVIEW_LENGTH) return line

    return line.substring(0, line.offsetByCodePoints(0, PREVIEW_LENGTH)) + "…"
}

/** What a message says on one line, without who sent it. */
internal fun DirectMessageResponse.preview(): String {
    val title = share?.novelTitle

    return when {
        removed -> "Message retiré"
        share?.spoilerHidden == true -> "Spoiler masqué"
        kind == MessageKind.GIF -> "GIF"
        kind == MessageKind.NOVEL -> listOfNotNull("Roman", title).joinToString(" · ")
        kind == MessageKind.CHAPTER -> listOfNotNull(share?.chapterNumber?.let { "Chapitre $it" } ?: "Chapitre",
            title).joinToString(" · ")
        kind == MessageKind.QUOTE -> listOfNotNull("Citation", title).joinToString(" · ")
        kind == MessageKind.POST -> post?.postPreview() ?: "Publication"
        else -> text.orEmpty()
    }
}

/** « Publication · LinaMoreau », or « Publication indisponible » once it is gone or out of reach. */
private fun MessagePostResponse.postPreview(): String =
    if (available) listOfNotNull("Publication", author?.pseudo).joinToString(" · ") else "Publication indisponible"

private val SharedKinds = setOf(MessageKind.NOVEL, MessageKind.CHAPTER, MessageKind.QUOTE)

/** The second line of a conversation row: « Demande envoyée » first while a request waits, « Vous : » before yours. */
internal fun DirectConversationResponse.previewLine(): String {
    val waiting = "Demande envoyée".takeIf { status == ConversationStatus.OUTGOING_REQUEST }
    val message = lastMessage ?: return waiting.orEmpty()
    val line = (ownPrefix() + message.preview()).messageExcerpt()

    return listOfNotNull(waiting, line).joinToString(" · ")
}

/** « Vous : » when the last message is the viewer's, else nothing. */
internal fun DirectConversationResponse.ownPrefix(): String =
    if (lastMessage?.senderId?.let { it != member.id } == true) "Vous : " else ""

/** The title of the novel the last message shares, which a row shows after a book; null for any other message. */
internal fun DirectConversationResponse.sharedTitle(): String? {
    val message = lastMessage?.takeUnless { it.removed || status == ConversationStatus.OUTGOING_REQUEST } ?: return null

    return message.share?.takeUnless { it.spoilerHidden }?.novelTitle?.takeIf { message.kind in SharedKinds }
}
