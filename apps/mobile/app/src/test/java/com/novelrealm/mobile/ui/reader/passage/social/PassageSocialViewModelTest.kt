package com.novelrealm.mobile.ui.reader.passage.social

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.api.discussion.FakeGifApi
import com.novelrealm.mobile.data.remote.api.passage.FakePassageApi
import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifAvailabilityDto
import com.novelrealm.mobile.data.remote.dto.passage.BlockActivityDto
import com.novelrealm.mobile.data.remote.dto.passage.ChapterActivityDto
import com.novelrealm.mobile.data.remote.dto.passage.CreatePassageCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.EmojiTallyDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageReactionDto
import com.novelrealm.mobile.data.remote.dto.passage.ReactToPassageRequestDto
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import com.novelrealm.mobile.data.repository.passage.PassageRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

private const val CHAPTER_ID = 7L
private const val BLOCK = 3
private const val FIRE = "🔥"
private const val MENTION_SEARCH_PAUSE_MILLIS = 250L
private const val NETWORK_ERROR = "Impossible de joindre le serveur. Vérifie ta connexion."

@OptIn(ExperimentalCoroutinesApi::class)
class PassageSocialViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var activity = ChapterActivityDto()
    private var thread: List<PassageCommentDto> = emptyList()
    private var reaction = PassageReactionDto()
    private var commentReactions = CommentReactionsDto(commentId = 0)
    private var votes = CommentVotesDto(commentId = 0)
    private var failure: Exception? = null

    private var activityRequests = 0
    private val threadRequests = mutableListOf<Int>()
    private val posted = mutableListOf<CreatePassageCommentRequestDto>()
    private val reactions = mutableListOf<ReactToPassageRequestDto>()
    private val deleted = mutableListOf<Long>()

    private val passageApi = FakePassageApi().apply {
        onActivity = {
            activityRequests++
            answer(activity)
        }
        onThread = { blockIndex ->
            threadRequests += blockIndex
            answer(thread)
        }
        onComment = { body ->
            posted += body
            answer(PassageCommentDto(id = posted.size.toLong(), body = body.body))
        }
        onReact = { body ->
            reactions += body
            answer(reaction)
        }
        onReactToComment = { _, _ -> answer(commentReactions) }
        onVoteComment = { _, _ -> answer(votes) }
        onDelete = { annotationId ->
            deleted += annotationId
            answer(Unit)
        }
    }

    private val searches = mutableListOf<String>()
    private val userApi = FakeUserApi().apply {
        onGetMe = { throw IOException("offline") }
        onSearch = { query ->
            searches += query
            listOf(UserSearchDto(id = 10, pseudo = "Bob"))
        }
    }

    private val gifApi = FakeGifApi().apply { onAvailability = { GifAvailabilityDto(available = true) } }

    private fun viewModel(chapterId: Long = CHAPTER_ID) = PassageSocialViewModel(
        chapterId = chapterId,
        passageRepository = PassageRepository(passageApi),
        userRepository = UserRepository(userApi),
        gifRepository = GifRepository(gifApi),
    )

    private fun <T> answer(value: T): T = failure?.let { throw it } ?: value

    @Test
    fun theActivityOfTheChapterLoadsWhenItOpens() = runTest {
        val block = BlockActivityDto(BLOCK, commentCount = 2)
        activity = ChapterActivityDto(blocks = listOf(block), orphanedComments = 4)

        val state = viewModel().state.value

        assertEquals(mapOf(BLOCK to block), state.activity)
        assertEquals(4L, state.orphanedComments)
        assertEquals(true, state.gifAvailable)
    }

    @Test
    fun withoutAChapterNoActivityIsRequested() = runTest {
        viewModel(chapterId = 0)

        assertEquals(0, activityRequests)
    }

    @Test
    fun theRainPlaysWhenAnEmojiIsAddedButNotWhenItIsRemoved() = runTest {
        val viewModel = viewModel()

        viewModel.state.test {
            assertNull(awaitItem().celebration)

            reaction = PassageReactionDto(BLOCK, listOf(FIRE), listOf(EmojiTallyDto(FIRE, 1)))
            viewModel.reactToBlock(BLOCK, FIRE)
            assertEquals(FIRE, awaitItem().celebration)

            viewModel.celebrationShown()
            assertNull(awaitItem().celebration)

            reaction = PassageReactionDto(BLOCK)
            viewModel.reactToBlock(BLOCK, FIRE)
            val removed = awaitItem()
            assertNull(removed.celebration)
            assertEquals(emptyMap<Int, BlockActivityDto>(), removed.activity)
        }
        assertEquals(List(2) { ReactToPassageRequestDto(BLOCK, FIRE) }, reactions)
    }

    @Test
    fun openingAThreadShowsTheCommentsOfItsBlock() = runTest {
        thread = listOf(comment(1))
        val viewModel = viewModel()

        viewModel.openThread(BLOCK)

        val state = viewModel.state.value
        assertEquals(BLOCK, state.threadBlock)
        assertEquals(listOf(comment(1)), state.thread)
        assertEquals(false, state.threadLoading)
        assertEquals(listOf(BLOCK), threadRequests)
    }

    @Test
    fun aThreadThatFailsToLoadShowsTheError() = runTest {
        failure = IOException()
        val viewModel = viewModel()

        viewModel.openThread(BLOCK)

        assertEquals(NETWORK_ERROR, viewModel.state.value.error)
        assertEquals(false, viewModel.state.value.threadLoading)
    }

    @Test
    fun sendingPostsTheTrimmedDraftThenEmptiesItAndReloadsTheThread() = runTest {
        val viewModel = viewModel()
        viewModel.openThread(BLOCK)
        viewModel.draftEditor.setDraft("  Superbe passage \n")
        viewModel.draftEditor.toggleSpoiler()

        viewModel.send()

        val request = CreatePassageCommentRequestDto(BLOCK, "Superbe passage", spoiler = true)
        assertEquals(listOf(request), posted)
        val state = viewModel.state.value
        assertEquals("", state.draft)
        assertEquals(false, state.spoiler)
        assertEquals(false, state.isSending)
        assertEquals(mapOf(BLOCK to BlockActivityDto(BLOCK, commentCount = 1)), state.activity)
        assertEquals(listOf(BLOCK, BLOCK), threadRequests)
    }

    @Test
    fun aReplyCarriesItsParentAndTheMentionOfItsAuthor() = runTest {
        val root = commentBy(1, userId = 10, pseudo = "Alice")
        thread = listOf(root)
        val viewModel = viewModel()
        viewModel.openThread(BLOCK)

        viewModel.draftEditor.startReply(root)
        viewModel.draftEditor.setDraft("@Alice tout à fait")
        viewModel.send()

        val request = posted.single()
        assertEquals(1L, request.parentId)
        assertEquals(listOf(10L), request.mentionedUserIds)
    }

    @Test
    fun nothingIsSentWithoutAnOpenThreadOrContent() = runTest {
        val viewModel = viewModel()
        viewModel.draftEditor.setDraft("Superbe")

        viewModel.send()
        viewModel.openThread(BLOCK)
        viewModel.draftEditor.setDraft(" ")
        viewModel.send()

        assertEquals(emptyList<CreatePassageCommentRequestDto>(), posted)
    }

    @Test
    fun aFailedSendKeepsTheDraftAndShowsTheError() = runTest {
        val viewModel = viewModel()
        viewModel.openThread(BLOCK)
        viewModel.draftEditor.setDraft("Superbe")
        failure = IOException()

        viewModel.send()

        val state = viewModel.state.value
        assertEquals("Superbe", state.draft)
        assertEquals(false, state.isSending)
        assertEquals(NETWORK_ERROR, state.error)
    }

    @Test
    fun deletingARootAlsoUncountsItsReplies() = runTest {
        activity = ChapterActivityDto(blocks = listOf(BlockActivityDto(BLOCK, commentCount = 3)))
        val root = comment(1, replies = listOf(comment(2)))
        val viewModel = viewModel()
        viewModel.openThread(BLOCK)

        viewModel.delete(root)

        assertEquals(listOf(1L), deleted)
        assertEquals(mapOf(BLOCK to BlockActivityDto(BLOCK, commentCount = 1)), viewModel.state.value.activity)
    }

    @Test
    fun closingTheThreadDropsItsDraftAndComments() = runTest {
        thread = listOf(comment(1))
        val viewModel = viewModel()
        viewModel.openThread(BLOCK)
        viewModel.draftEditor.setDraft("Brouillon")

        viewModel.closeThread()

        val state = viewModel.state.value
        assertNull(state.threadBlock)
        assertEquals(emptyList<PassageCommentDto>(), state.thread)
        assertEquals("", state.draft)
    }

    @Test
    fun reactionsAndVotesOnACommentApplyTheServerAnswer() = runTest {
        thread = listOf(comment(1, replies = listOf(comment(2))))
        val tallies = listOf(EmojiTallyDto(FIRE, 2))
        commentReactions = CommentReactionsDto(2, reactions = tallies, myReactions = listOf(FIRE))
        votes = CommentVotesDto(commentId = 1, likes = 5, myVote = 1)
        val viewModel = viewModel()
        viewModel.openThread(BLOCK)

        viewModel.reactToComment(2, FIRE)
        viewModel.voteComment(1, 1)

        val reply = comment(2).copy(reactions = tallies, myReactions = listOf(FIRE))
        val expected = listOf(comment(1, replies = listOf(reply)).copy(likes = 5, myVote = 1))
        assertEquals(expected, viewModel.state.value.thread)
    }

    @Test
    fun aFailedReactionToABlockIsShownOnThePageUntilItIsSeen() = runTest {
        failure = IOException()
        val viewModel = viewModel()

        viewModel.reactToBlock(BLOCK, FIRE)

        assertEquals(NETWORK_ERROR, viewModel.state.value.reactionError)
        assertNull(viewModel.state.value.error)

        viewModel.reactionErrorShown()
        assertNull(viewModel.state.value.reactionError)
    }

    @Test
    fun aSentCommentDropsTheMentionSearchStillWaiting() = runTest {
        val viewModel = viewModel()
        viewModel.openThread(BLOCK)

        viewModel.draftEditor.setDraft("Merci @Bo")
        viewModel.send()
        advanceTimeBy(MENTION_SEARCH_PAUSE_MILLIS * 2)

        assertEquals(emptyList<String>(), searches)
        assertEquals(emptyList<UserSearchDto>(), viewModel.state.value.mentionSuggestions)
    }
}
