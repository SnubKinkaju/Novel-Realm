package com.novelrealm.mobile.ui.reader.comment.discussion

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.data.repository.account.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val Reply = ChapterCommentDto(id = 21, userId = 30, pseudo = "Carole", body = "Réponse")
private val MyRoot = ChapterCommentDto(id = 1, userId = 10, pseudo = "Moi", body = "Le mien", mine = true)
private val AnsweredRoot =
    ChapterCommentDto(id = 2, userId = 20, pseudo = "Bob", body = "Racine", replies = listOf(Reply))
private val Gif = GifDto(id = "g", url = "https://gif/anim.gif", previewUrl = "https://gif/still.png")

class CommentComposerControllerTest {

    private val state = MutableStateFlow(ChapterCommentsUiState(threads = listOf(MyRoot, AnsweredRoot)))

    @Test
    fun replyingToAReplyOpensTheDraftOnAMentionOfItsAuthor() = runTest {
        val composer = composer()

        state.test {
            composer.startReply(rootId = 2, toUserId = 30, toPseudo = "Carole", mention = true)

            val opened = expectMostRecentItem()
            assertTrue(opened.composerOpen)
            assertEquals("@Carole ", opened.draft)
            assertEquals(ComposerTarget.Reply(rootId = 2, toPseudo = "Carole"), opened.target)
        }
    }

    @Test
    fun replyingToTheRootOpensAnEmptyDraft() = runTest {
        val composer = composer()

        state.test {
            composer.startReply(rootId = 2, toUserId = 20, toPseudo = "Bob", mention = false)

            assertEquals("", expectMostRecentItem().draft)
        }
    }

    @Test
    fun editingOpensTheDraftOnTheMessage() = runTest {
        val composer = composer()

        state.test {
            composer.startEdit(Reply, rootId = 2)

            val opened = expectMostRecentItem()
            assertEquals("Réponse", opened.draft)
            assertEquals(ComposerTarget.Edit(Reply, rootId = 2), opened.target)
        }
    }

    @Test
    fun aBareAtOffersTheOtherParticipantsAndPickingOneCompletesTheDraft() = runTest {
        val composer = composer()

        state.test {
            composer.startNewThread()
            composer.setDraft("Salut @")
            val suggestions = expectMostRecentItem().mentionSuggestions
            assertEquals(listOf(UserSearchDto(20, "Bob"), UserSearchDto(30, "Carole")), suggestions)

            composer.pickMention(suggestions.first())
            val picked = expectMostRecentItem()
            assertEquals("Salut @Bob ", picked.draft)
            assertEquals(emptyList<UserSearchDto>(), picked.mentionSuggestions)
        }
    }

    @Test
    fun typingClearsThePreviousSendError() = runTest {
        val composer = composer()
        state.value = state.value.copy(sendError = "Échec")

        state.test {
            composer.setDraft("Bravo")

            assertNull(expectMostRecentItem().sendError)
        }
    }

    @Test
    fun attachingAGifClosesThePickerAndClosingTheComposerDropsTheGif() = runTest {
        val composer = composer()

        state.test {
            composer.startNewThread()
            composer.openGifPicker()
            assertTrue(expectMostRecentItem().gifPickerOpen)

            composer.attachGif(Gif)
            val attached = expectMostRecentItem()
            assertFalse(attached.gifPickerOpen)
            assertEquals(Gif, attached.attachedGif)

            composer.closeComposer()
            val closed = expectMostRecentItem()
            assertNull(closed.attachedGif)
            assertFalse(closed.composerOpen)
        }
    }

    @Test
    fun aRemovedGifLeavesTheDraftOpen() = runTest {
        val composer = composer()

        state.test {
            composer.startNewThread()
            composer.attachGif(Gif)
            composer.removeGif()

            val afterRemoval = expectMostRecentItem()
            assertNull(afterRemoval.attachedGif)
            assertTrue(afterRemoval.composerOpen)
        }
    }

    private fun TestScope.composer(): CommentComposerController {
        val mentions = MentionAutocomplete(UserRepository(FakeUserApi()), backgroundScope) { suggestions ->
            state.value = state.value.copy(mentionSuggestions = suggestions)
        }

        return CommentComposerController(state, mentions)
    }
}
