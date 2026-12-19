package com.novelrealm.mobile.feature.messages.draft

import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.GifResponse
import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.client.model.ReplyResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.messages.preview.messageExcerpt
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageDraftTest {
    @Test
    fun unicodeLimitCountsEachSupplementaryCharacterOnce() {
        val text = String(Character.toChars(0x1F642)).repeat(MESSAGE_LIMIT)
        assertTrue(MessageDraft(text).valid)
        assertFalse(MessageDraft(text + "x").valid)
        assertEquals(text, MessageDraft(text + "x").withTextLimit().text)
        assertFalse(MessageDraft("  ").valid)
    }

    @Test
    fun aTruncatedMessagePreviewKeepsTheLastEmojiWhole() {
        val prefix = "a".repeat(71)
        val emoji = String(Character.toChars(0x1F642))

        assertEquals(prefix + emoji + "…", (prefix + emoji + "!").messageExcerpt())
    }

    @Test
    fun retryRetainsTheKeyReplyAndOnlyMentionsStillInTheText() {
        val target = ReplyResponse("Hi", 41, MessageKind.TEXT, false, 2)
        val draft = MessageDraft("@Aline !", reply = target, mentions = listOf(
            DirectMemberResponse(avatarUrl = null, id = 2, pseudo = "Aline"),
            DirectMemberResponse(avatarUrl = null, id = 3, pseudo = "Alice")))
        val entry = PendingMessage.from(draft)
        val retry = entry.copy(failed = true)

        assertEquals(entry.draft.request(entry.clientId), retry.draft.request(retry.clientId))
        assertEquals(41L, retry.draft.request(retry.clientId).replyToId)
        assertEquals(listOf(2L), retry.draft.request(retry.clientId).mentionedUserIds)
    }

    @Test
    fun aSharedQuoteSendsOnlyItsServerId() {
        val card = MessageShareResponse(0, 17, 1, null, null, 5, null, "Book", 42, "Private passage", false, false)
        val request = MessageDraft("Unsent @Aline", MessageKind.QUOTE, share = card,
            mentions = listOf(DirectMemberResponse(avatarUrl = null, id = 2, pseudo = "Aline")))
            .request(UUID.randomUUID())

        assertEquals(42L, request.objectId)
        assertNull(request.text)
        assertNull(request.gifUrl)
        assertNull(request.mentionedUserIds)
    }

    @Test
    fun aGifSendsWhatThePickerKnewOfItSoThatThePeerCanSaveIt() {
        val gif = GifResponse(height = 160, id = "happy-cat", previewUrl = "https://klipy/cat.jpg",
            url = "https://klipy/cat.gif", width = 220)
        val request = MessageDraft(kind = MessageKind.GIF, gif = gif).request(UUID.randomUUID())

        assertEquals("https://klipy/cat.gif", request.gifUrl)
        assertEquals("https://klipy/cat.jpg", request.gifPreviewUrl)
        assertEquals("happy-cat", request.gifId)
        assertEquals(220 to 160, request.gifWidth to request.gifHeight)
    }

    @Test
    fun anAttachmentWithTextSplitsIntoTheCardThenTheText() {
        val card = MessageShareResponse(null, null, null, null, null, 5, null, "Book", null, null, false, false)
        val mention = DirectMemberResponse(avatarUrl = null, id = 2, pseudo = "Aline")
        val parts = MessageDraft("Lis @Aline", MessageKind.NOVEL, share = card, mentions = listOf(mention)).split()

        assertEquals(listOf(MessageKind.NOVEL, MessageKind.TEXT), parts.map { it.kind })
        assertEquals("", parts.first().text)
        assertEquals(listOf(mention), parts.last().mentions)
        assertEquals(1, MessageDraft("Hi").split().size)
        assertTrue(MessageDraft(kind = MessageKind.GIF, gif = GifResponse(0, "g", "g", "g", 0)).valid)
    }

    @Test
    fun aMissingNetworkOrAServerFailingForNowWaitsWhereARefusalFails() {
        val entry = PendingMessage.from(MessageDraft("Hi"))
        val offline = ApiResult.Error(null, "offline")
        val unavailable = ApiResult.Error(503, "")
        val refused = ApiResult.Error(400, "")

        assertTrue(entry.afterError(offline).waiting)
        assertFalse(entry.afterError(offline).failed)
        assertTrue(entry.afterError(unavailable).waiting)
        assertTrue(entry.afterError(refused).failed)
        assertFalse(entry.afterError(refused).sending().failed)
    }
}
