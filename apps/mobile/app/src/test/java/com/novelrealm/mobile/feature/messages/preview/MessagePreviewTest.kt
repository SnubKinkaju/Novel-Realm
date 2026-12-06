package com.novelrealm.mobile.feature.messages.preview

import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.MessagePostResponse
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.feature.messages.draft.MessageDraft
import com.novelrealm.mobile.feature.messages.draft.PendingMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessagePreviewTest {
    private val peer = DirectMemberResponse(null, 2, "Margaux")
    private val text = PendingMessage.from(MessageDraft("Tu as lu\n\nle  dernier ?")).bubble(1, 2)
    private val chat = DirectConversationResponse(false, 1, text, peer, false, false, ConversationStatus.ACTIVE, 0)
    private val book = MessageShareResponse(null, 3, 12, null, 5, "Le Nom du vent", null, null, false, false)

    @Test
    fun aSharedPostNamesItsAuthorOrSaysItIsGone() {
        val post = MessagePostResponse(postId = 9, available = true, author = peer, excerpt = "Relu",
            thumbnailUrl = null, bookTitle = null, spoilerHidden = false, spoiler = false)
        val shared = text.copy(kind = MessageKind.POST, post = post)

        assertEquals("Publication · Margaux", shared.preview())
        assertEquals("Publication indisponible", shared.copy(post = post.copy(available = false)).preview())
    }

    @Test
    fun eachKindOfMessageReadsOnOneLine() {
        assertEquals("Tu as lu le dernier ?", text.preview().messageExcerpt())
        assertEquals("Message retiré", text.copy(removed = true).preview())
        assertEquals("GIF", text.copy(kind = MessageKind.GIF).preview())
        assertEquals("Roman · Le Nom du vent", text.copy(kind = MessageKind.NOVEL, share = book).preview())
        assertEquals("Chapitre 12 · Le Nom du vent", text.copy(kind = MessageKind.CHAPTER, share = book).preview())
        assertEquals("Citation · Le Nom du vent", text.copy(kind = MessageKind.QUOTE, share = book).preview())
        assertEquals("Spoiler masqué", text.copy(kind = MessageKind.QUOTE,
            share = book.copy(spoilerHidden = true)).preview())
    }

    @Test
    fun yourLastMessageSaysVousAndAWaitingRequestSaysSo() {
        assertEquals("Tu as lu le dernier ?", chat.previewLine())
        assertEquals("Vous : Tu as lu le dernier ?", chat.copy(lastMessage = text.copy(senderId = 1)).previewLine())
        assertEquals("Demande envoyée · Vous : Tu as lu le dernier ?", chat.copy(lastMessage = text.copy(senderId = 1),
            status = ConversationStatus.OUTGOING_REQUEST).previewLine())
        assertEquals("Demande envoyée", chat.copy(lastMessage = null,
            status = ConversationStatus.OUTGOING_REQUEST).previewLine())
        assertEquals("", chat.copy(lastMessage = null).previewLine())
    }

    @Test
    fun aSharedNovelIsNamedByItsTitleUnlessItIsHidden() {
        val shared = text.copy(kind = MessageKind.CHAPTER, share = book)

        assertEquals("Le Nom du vent", chat.copy(lastMessage = shared).sharedTitle())
        assertEquals("Vous : ", chat.copy(lastMessage = shared.copy(senderId = 1)).ownPrefix())
        assertNull(chat.copy(lastMessage = shared.copy(share = book.copy(spoilerHidden = true))).sharedTitle())
        assertNull(chat.copy(lastMessage = shared.copy(removed = true)).sharedTitle())
        assertNull(chat.sharedTitle())
    }
}
