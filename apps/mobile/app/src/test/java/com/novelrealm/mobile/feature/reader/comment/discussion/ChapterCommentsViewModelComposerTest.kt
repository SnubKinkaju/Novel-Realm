package com.novelrealm.mobile.feature.reader.comment.discussion

import com.novelrealm.client.model.CommentCountResponse
import com.novelrealm.client.model.GifAvailabilityResponse
import com.novelrealm.client.model.UserSearchResponse
import com.novelrealm.mobile.core.data.account.mentionCandidate
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentApi
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentFeedbackApi
import com.novelrealm.mobile.core.data.discussion.FakeGifApi
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.discussion.chapterComment
import com.novelrealm.mobile.core.data.discussion.chapterCommentPage
import com.novelrealm.mobile.core.data.discussion.gif
import com.novelrealm.mobile.core.data.live.chapterLiveRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val CHAPTER_ID = 7L

private val Reply = chapterComment(id = 21, body = "Réponse").copy(userId = 30, pseudo = "Carole")
private val MyRoot = chapterComment(id = 1, body = "Le mien").copy(userId = 10, pseudo = "Moi", mine = true)
private val AnsweredRoot =
    chapterComment(id = 2, body = "Racine").copy(userId = 20, pseudo = "Bob", replies = listOf(Reply))
private val Gif = gif(id = "g", url = "https://gif/anim.gif").copy(previewUrl = "https://gif/still.png")

class ChapterCommentsViewModelComposerTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val commentApi = FakeChapterCommentApi().apply {
        onList = { _, page -> chapterCommentPage(listOf(MyRoot, AnsweredRoot), page = page, totalPages = 1) }
        onCount = { CommentCountResponse(3) }
        onCreate = { throw IOException("offline") }
    }

    /** Built on first use, once the rule has set the main dispatcher the ViewModel loads on. */
    private val viewModel by lazy {
        ChapterCommentsViewModel(
            chapterId = CHAPTER_ID,
            commentRepository = CommentRepository(commentApi, FakeChapterCommentFeedbackApi()),
            userRepository = userRepository(),
            gifRepository = GifRepository(FakeGifApi().apply { onAvailability = { GifAvailabilityResponse(true) } }),
            chapterLiveRepository = chapterLiveRepository(),
        )
    }

    @Test
    fun replyingToAReplyOpensTheDraftOnAMentionOfItsAuthor() = runTest {
        viewModel.onAction(
            ChapterCommentsAction.StartReply(rootId = 2, toUserId = 30, toPseudo = "Carole", mention = true),
        )

        val opened = viewModel.uiState.value
        assertTrue(opened.composerOpen)
        assertEquals("@Carole ", opened.draft)
        assertEquals(ComposerTarget.Reply(rootId = 2, toPseudo = "Carole"), opened.target)
    }

    @Test
    fun replyingToTheRootOpensAnEmptyDraft() = runTest {
        viewModel.onAction(
            ChapterCommentsAction.StartReply(rootId = 2, toUserId = 20, toPseudo = "Bob", mention = false),
        )

        assertEquals("", viewModel.uiState.value.draft)
    }

    @Test
    fun editingOpensTheDraftOnTheMessage() = runTest {
        viewModel.onAction(ChapterCommentsAction.StartEdit(Reply, rootId = 2))

        val opened = viewModel.uiState.value
        assertEquals("Réponse", opened.draft)
        assertEquals(ComposerTarget.Edit(Reply, rootId = 2), opened.target)
    }

    @Test
    fun aBareAtOffersTheOtherParticipantsAndPickingOneCompletesTheDraft() = runTest {
        viewModel.onAction(ChapterCommentsAction.StartNewThread)
        viewModel.onAction(ChapterCommentsAction.ChangeDraft("Salut @"))

        val suggestions = viewModel.uiState.value.mentionSuggestions
        assertEquals(listOf(mentionCandidate(20, "Bob"), mentionCandidate(30, "Carole")), suggestions)

        viewModel.onAction(ChapterCommentsAction.PickMention(suggestions.first()))

        val picked = viewModel.uiState.value
        assertEquals("Salut @Bob ", picked.draft)
        assertEquals(emptyList<UserSearchResponse>(), picked.mentionSuggestions)
    }

    @Test
    fun typingClearsThePreviousSendError() = runTest {
        viewModel.onAction(ChapterCommentsAction.StartNewThread)
        viewModel.onAction(ChapterCommentsAction.ChangeDraft("Bravo"))
        viewModel.onAction(ChapterCommentsAction.Send)
        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", viewModel.uiState.value.sendError)

        viewModel.onAction(ChapterCommentsAction.ChangeDraft("Bravo !"))

        assertNull(viewModel.uiState.value.sendError)
    }

    @Test
    fun attachingAGifClosesThePickerAndClosingTheComposerDropsTheGif() = runTest {
        viewModel.onAction(ChapterCommentsAction.StartNewThread)
        viewModel.onAction(ChapterCommentsAction.OpenGifPicker)
        assertTrue(viewModel.uiState.value.gifPickerOpen)

        viewModel.onAction(ChapterCommentsAction.AttachGif(Gif))

        val attached = viewModel.uiState.value
        assertFalse(attached.gifPickerOpen)
        assertEquals(Gif, attached.attachedGif)

        viewModel.onAction(ChapterCommentsAction.CloseComposer)

        val closed = viewModel.uiState.value
        assertNull(closed.attachedGif)
        assertFalse(closed.composerOpen)
    }

    @Test
    fun aRemovedGifLeavesTheDraftOpen() = runTest {
        viewModel.onAction(ChapterCommentsAction.StartNewThread)
        viewModel.onAction(ChapterCommentsAction.AttachGif(Gif))
        viewModel.onAction(ChapterCommentsAction.RemoveGif)

        val afterRemoval = viewModel.uiState.value
        assertNull(afterRemoval.attachedGif)
        assertTrue(afterRemoval.composerOpen)
    }
}
