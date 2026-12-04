package com.novelrealm.mobile.ui.reader.comment.discussion

import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterCommentsUiStateTest {

    private val gif = GifDto(id = "g", url = "https://gif/anim.gif", previewUrl = "https://gif/still.png")
    private val edit = ComposerTarget.Edit(ChapterCommentDto(id = 1, body = "Avant"), rootId = null)

    @Test
    fun aBlankDraftCannotBeSentUnlessAGifCarriesTheNewMessage() {
        assertFalse(ChapterCommentsUiState(draft = "   ").canSend)
        assertTrue(ChapterCommentsUiState(draft = "Bravo").canSend)
        assertTrue(ChapterCommentsUiState(draft = "", attachedGif = gif).canSend)
        assertFalse(ChapterCommentsUiState(draft = "", attachedGif = gif, target = edit).canSend)
    }

    @Test
    fun nothingCanBeSentWhileAMessageIsSending() {
        assertFalse(ChapterCommentsUiState(draft = "Bravo", isSending = true).canSend)
    }

    @Test
    fun aGifJoinsOnlyANewMessageWhenTheServerOffersThem() {
        assertTrue(ChapterCommentsUiState(gifAvailable = true).canAttachGif)
        assertFalse(ChapterCommentsUiState(gifAvailable = false).canAttachGif)
        assertFalse(ChapterCommentsUiState(gifAvailable = true, attachedGif = gif).canAttachGif)
        assertFalse(ChapterCommentsUiState(gifAvailable = true, target = edit).canAttachGif)
    }

    @Test
    fun openingTheComposerClearsThePreviousAttempt() {
        val previous = ChapterCommentsUiState(
            sendError = "Échec",
            mentionSuggestions = listOf(UserSearchDto(1, "Alice")),
            attachedGif = gif,
        )

        val opened = previous.withComposerOpen(ComposerTarget.Reply(rootId = 2, toPseudo = "Bob"), draft = "@Bob ")

        assertEquals(
            ChapterCommentsUiState(composerOpen = true, target = ComposerTarget.Reply(2, "Bob"), draft = "@Bob "),
            opened,
        )
    }

    @Test
    fun closingTheComposerForgetsTheDraftAndItsGif() {
        val open = ChapterCommentsUiState(composerOpen = true, draft = "Brouillon", target = edit, gifPickerOpen = true)

        assertEquals(ChapterCommentsUiState(), open.withComposerClosed())
    }

    @Test
    fun aPublishedReplyClosesTheComposerAndCountsOneMoreMessage() {
        val root = ChapterCommentDto(id = 2, body = "Racine")
        val created = ChapterCommentDto(id = 3, body = "Réponse")
        val sending = ChapterCommentsUiState(
            threads = listOf(root),
            total = 1,
            composerOpen = true,
            isSending = true,
            draft = "Réponse",
            target = ComposerTarget.Reply(rootId = 2, toPseudo = null),
        )

        val expected = ChapterCommentsUiState(threads = listOf(root.copy(replies = listOf(created))), total = 2)

        assertEquals(expected, sending.withPublished(created, rootId = 2))
    }

    @Test
    fun aSavedEditClosesTheComposerAndReplacesTheMessage() {
        val saved = ChapterCommentDto(id = 1, body = "Après", edited = true)
        val sending = ChapterCommentsUiState(
            threads = listOf(edit.comment),
            composerOpen = true,
            isSending = true,
            draft = "Après",
            target = edit,
        )

        assertEquals(ChapterCommentsUiState(threads = listOf(saved)), sending.withEdited(saved, rootId = null))
    }

    @Test
    fun aDeletionNeverTakesTheTotalBelowZero() {
        val state = ChapterCommentsUiState(threads = listOf(ChapterCommentDto(id = 1)), total = 0)

        assertEquals(ChapterCommentsUiState(threads = emptyList(), total = 0), state.withDeleted(1, rootId = null))
    }
}
