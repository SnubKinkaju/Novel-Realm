package com.novelrealm.mobile.ui.reader.passage.social

import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.data.remote.dto.passage.BlockActivityDto
import com.novelrealm.mobile.data.repository.passage.PassageRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLOCK = 2

private val Gif = GifDto(id = "wave", url = "https://gifs.example.org/wave.gif")

class PassageSocialUiStateTest {

    @Test
    fun aDraftIsSentWithTextOrWithAGifAlone() {
        assertTrue(PassageSocialUiState(draft = "Superbe").canSend)
        assertTrue(PassageSocialUiState(attachedGif = Gif).canSend)
    }

    @Test
    fun aBlankTooLongOrAlreadySendingDraftIsNotSent() {
        assertFalse(PassageSocialUiState(draft = "  \n").canSend)
        assertFalse(PassageSocialUiState(draft = "x".repeat(PassageRepository.MAX_BODY_LENGTH + 1)).canSend)
        assertFalse(PassageSocialUiState(draft = "Superbe", isSending = true).canSend)
        assertTrue(PassageSocialUiState(draft = "x".repeat(PassageRepository.MAX_BODY_LENGTH)).canSend)
    }

    @Test
    fun closingTheThreadDropsTheDraftButKeepsTheActivityOfTheChapter() {
        val activity = mapOf(BLOCK to BlockActivityDto(BLOCK, commentCount = 1))
        val open = openDraft().copy(activity = activity, threadBlock = BLOCK, thread = listOf(comment(1)))

        val closed = open.withThreadClosed()

        assertEquals(PassageSocialUiState(activity = activity, myPseudo = "Zoé"), closed)
    }

    @Test
    fun aSentCommentEmptiesTheDraftAndCountsOneMoreCommentOnItsBlock() {
        val open = openDraft().copy(threadBlock = BLOCK, isSending = true)

        val sent = open.withCommentSent(BLOCK)

        val expected = PassageSocialUiState(
            threadBlock = BLOCK,
            activity = mapOf(BLOCK to BlockActivityDto(BLOCK, commentCount = 1)),
            myPseudo = "Zoé",
        )

        assertEquals(expected, sent)
    }

    private fun openDraft() = PassageSocialUiState(
        draft = "@Alice superbe",
        spoiler = true,
        replyTo = comment(1),
        mentionSuggestions = listOf(UserSearchDto(id = 10, pseudo = "Alice")),
        gifPickerOpen = true,
        attachedGif = Gif,
        myPseudo = "Zoé",
    )
}
