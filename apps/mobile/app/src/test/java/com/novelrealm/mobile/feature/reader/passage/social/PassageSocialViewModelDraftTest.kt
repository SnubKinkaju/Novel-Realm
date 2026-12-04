package com.novelrealm.mobile.feature.reader.passage.social

import com.novelrealm.client.model.CreatePassageCommentRequest
import com.novelrealm.client.model.GifAvailabilityResponse
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.client.model.UserResponse
import com.novelrealm.client.model.UserSearchResponse
import com.novelrealm.mobile.core.data.account.FakeProfileApi
import com.novelrealm.mobile.core.data.account.FakeUserApi
import com.novelrealm.mobile.core.data.account.mentionCandidate
import com.novelrealm.mobile.core.data.account.user
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.discussion.FakeGifApi
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.live.chapterLiveRepository
import com.novelrealm.mobile.core.data.passage.FakePassageActivityApi
import com.novelrealm.mobile.core.data.passage.FakePassageCommentApi
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.passage.passageComment
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val CHAPTER_ID = 7L
private const val BLOCK = 3
private const val SEARCH_PAUSE_MILLIS = 250L

private val Alice = mentionCandidate(id = 10, pseudo = "Alice")

@OptIn(ExperimentalCoroutinesApi::class)
class PassageSocialViewModelDraftTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var me: UserResponse? = null
    private var thread: List<PassageCommentResponse> = emptyList()
    private var searchResults: List<UserSearchResponse> = emptyList()
    private val searches = mutableListOf<String>()
    private val posted = mutableListOf<CreatePassageCommentRequest>()

    private val profileApi = FakeProfileApi().apply { onMe = { me ?: throw IOException() } }
    private val userApi = FakeUserApi().apply {
        onSearch = { query ->
            searches += query
            searchResults
        }
    }

    private val passageCommentApi = FakePassageCommentApi().apply {
        onThread = { thread }
        onComment = { body ->
            posted += body
            passageComment(id = posted.size.toLong(), body = body.body.orEmpty())
        }
    }

    private fun viewModel() = PassageSocialViewModel(
        chapterId = CHAPTER_ID,
        passageRepository = PassageRepository(FakePassageActivityApi(), passageCommentApi),
        userRepository = userRepository(profileApi, userApi),
        gifRepository = GifRepository(FakeGifApi().apply { onAvailability = { GifAvailabilityResponse(false) } }),
        chapterLiveRepository = chapterLiveRepository(),
    )

    /** The ViewModel with the thread of [BLOCK] open, where a draft can be sent. */
    private fun threadOpen(): PassageSocialViewModel =
        viewModel().apply { onAction(PassageSocialAction.OpenThread(BLOCK)) }

    @Test
    fun theReaderIsShownAtTheHeadOfTheComposer() = runTest {
        me = user(id = 1, pseudo = "Zoé", email = "zoe@example.org").copy(avatarUrl = "/avatars/zoe.png")

        val state = viewModel().uiState.value

        assertEquals("/avatars/zoe.png", state.myAvatarUrl)
        assertEquals("Zoé", state.myPseudo)
    }

    @Test
    fun withoutAProfileTheComposerKeepsTheInitial() = runTest {
        assertNull(viewModel().uiState.value.myPseudo)
    }

    @Test
    fun theMentionButtonTypesAnAtAfterASpaceWhenNeeded() = runTest {
        val viewModel = viewModel()

        val typedAfter = listOf("" to "@", "Salut" to "Salut @", "Salut " to "Salut @", "Salut\n" to "Salut\n@")

        typedAfter.forEach { (draft, typed) ->
            viewModel.onAction(PassageSocialAction.ChangeDraft(draft))
            viewModel.onAction(PassageSocialAction.InsertMentionTrigger)

            assertEquals(typed, viewModel.uiState.value.draft)
        }

        assertEquals(emptyList<String>(), searches)
    }

    @Test
    fun aLoneAtSuggestsThePeopleOfTheThreadWithoutARequest() = runTest {
        thread = listOf(commentBy(1, Alice.id, Alice.pseudo), commentBy(2, userId = 11, pseudo = "Bob"))

        val viewModel = threadOpen()

        viewModel.onAction(PassageSocialAction.ChangeDraft("Merci @"))
        advanceTimeBy(SEARCH_PAUSE_MILLIS * 2)
        runCurrent()

        val expected = listOf(Alice, mentionCandidate(id = 11, pseudo = "Bob"))
        assertEquals(expected, viewModel.uiState.value.mentionSuggestions)
        assertEquals(emptyList<String>(), searches)
    }

    @Test
    fun aTypedMentionIsSearchedOnceTheReaderPauses() = runTest {
        searchResults = listOf(Alice)

        val viewModel = viewModel()

        viewModel.onAction(PassageSocialAction.ChangeDraft("@A"))
        advanceTimeBy(SEARCH_PAUSE_MILLIS / 2)
        viewModel.onAction(PassageSocialAction.ChangeDraft("@Al"))
        advanceTimeBy(SEARCH_PAUSE_MILLIS - 1)
        runCurrent()
        assertEquals(emptyList<String>(), searches)

        advanceTimeBy(SEARCH_PAUSE_MILLIS * 2)
        runCurrent()
        assertEquals(listOf("Al"), searches)
        assertEquals(listOf(Alice), viewModel.uiState.value.mentionSuggestions)
    }

    @Test
    fun leavingTheMentionClearsTheSuggestions() = runTest {
        thread = listOf(commentBy(1, Alice.id, Alice.pseudo))

        val viewModel = threadOpen()
        viewModel.onAction(PassageSocialAction.ChangeDraft("Merci @"))

        viewModel.onAction(PassageSocialAction.ChangeDraft("Merci"))

        assertEquals(emptyList<UserSearchResponse>(), viewModel.uiState.value.mentionSuggestions)
    }

    @Test
    fun aPickedMentionReplacesTheQueryAndIsSentWhileItStaysInTheText() = runTest {
        val viewModel = threadOpen()
        viewModel.onAction(PassageSocialAction.ChangeDraft("Merci @Al"))

        viewModel.onAction(PassageSocialAction.PickMention(Alice))

        assertEquals("Merci @Alice ", viewModel.uiState.value.draft)
        assertEquals(emptyList<UserSearchResponse>(), viewModel.uiState.value.mentionSuggestions)
        viewModel.onAction(PassageSocialAction.Send)
        assertEquals(listOf(Alice.id), posted.single().mentionedUserIds)
    }

    @Test
    fun answeringSomeoneElseOnAnEmptyDraftMentionsThem() = runTest {
        val viewModel = threadOpen()
        val target = commentBy(2, userId = 11, pseudo = "Bob")

        viewModel.onAction(PassageSocialAction.StartReply(target))

        assertEquals("@Bob ", viewModel.uiState.value.draft)
        assertEquals(target, viewModel.uiState.value.replyTo)
        viewModel.onAction(PassageSocialAction.ChangeDraft("@Bob d'accord"))
        viewModel.onAction(PassageSocialAction.Send)
        assertEquals(listOf(11L), posted.single().mentionedUserIds)
    }

    @Test
    fun answeringOnAStartedDraftOrOneselfKeepsTheDraft() = runTest {
        val viewModel = threadOpen()
        viewModel.onAction(PassageSocialAction.ChangeDraft("Déjà commencé"))

        viewModel.onAction(PassageSocialAction.StartReply(commentBy(2, userId = 11, pseudo = "Bob")))
        assertEquals("Déjà commencé", viewModel.uiState.value.draft)

        viewModel.onAction(PassageSocialAction.ChangeDraft(""))
        viewModel.onAction(PassageSocialAction.StartReply(commentBy(3, userId = 12, pseudo = "Moi", mine = true)))
        assertEquals("", viewModel.uiState.value.draft)
        viewModel.onAction(PassageSocialAction.ChangeDraft("@Bob @Moi"))
        viewModel.onAction(PassageSocialAction.Send)
        assertEquals(emptyList<Long>(), posted.single().mentionedUserIds)
    }

    @Test
    fun closingTheThreadForgetsTheMentionsAndThePendingSearch() = runTest {
        val viewModel = threadOpen()
        viewModel.onAction(PassageSocialAction.PickMention(Alice))
        viewModel.onAction(PassageSocialAction.ChangeDraft("@Alice @Bo"))

        viewModel.onAction(PassageSocialAction.CloseThread)
        advanceTimeBy(SEARCH_PAUSE_MILLIS * 2)
        runCurrent()

        assertEquals(emptyList<String>(), searches)
        viewModel.onAction(PassageSocialAction.OpenThread(BLOCK))
        viewModel.onAction(PassageSocialAction.ChangeDraft("@Alice"))
        viewModel.onAction(PassageSocialAction.Send)
        assertEquals(emptyList<Long>(), posted.single().mentionedUserIds)
    }
}
