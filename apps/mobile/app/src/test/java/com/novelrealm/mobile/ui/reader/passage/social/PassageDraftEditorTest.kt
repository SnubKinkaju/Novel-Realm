package com.novelrealm.mobile.ui.reader.passage.social

import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.repository.account.UserRepository
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val SEARCH_PAUSE_MILLIS = 250L

private val Alice = UserSearchDto(id = 10, pseudo = "Alice")

@OptIn(ExperimentalCoroutinesApi::class)
class PassageDraftEditorTest {

    private var me: UserDto? = null
    private var searchResults: List<UserSearchDto> = emptyList()
    private val searches = mutableListOf<String>()

    private val userApi = FakeUserApi().apply {
        onGetMe = { me ?: throw IOException() }
        onSearch = { query ->
            searches += query
            searchResults
        }
    }
    private val state = MutableStateFlow(PassageSocialUiState())

    private fun CoroutineScope.editor(): PassageDraftEditor = PassageDraftEditor(state, this, UserRepository(userApi))

    @Test
    fun theReaderIsShownAtTheHeadOfTheComposer() = runTest {
        me = UserDto(id = 1, pseudo = "Zoé", email = "zoe@example.org", avatarUrl = "/avatars/zoe.png")

        backgroundScope.editor()
        runCurrent()

        assertEquals("/avatars/zoe.png", state.value.myAvatarUrl)
        assertEquals("Zoé", state.value.myPseudo)
    }

    @Test
    fun withoutAProfileTheComposerKeepsTheInitial() = runTest {
        backgroundScope.editor()
        runCurrent()

        assertNull(state.value.myPseudo)
    }

    @Test
    fun theMentionButtonTypesAnAtAfterASpaceWhenNeeded() = runTest {
        val editor = backgroundScope.editor()

        val typedAfter = listOf("" to "@", "Salut" to "Salut @", "Salut " to "Salut @", "Salut\n" to "Salut\n@")

        typedAfter.forEach { (draft, typed) ->
            editor.setDraft(draft)
            editor.insertMentionTrigger()

            assertEquals(typed, state.value.draft)
        }
        assertEquals(emptyList<String>(), searches)
    }

    @Test
    fun aLoneAtSuggestsThePeopleOfTheThreadWithoutARequest() = runTest {
        val bob = commentBy(2, userId = 11, pseudo = "Bob")
        state.value = PassageSocialUiState(thread = listOf(commentBy(1, Alice.id, Alice.pseudo), bob))
        val editor = backgroundScope.editor()

        editor.setDraft("Merci @")
        advanceTimeBy(SEARCH_PAUSE_MILLIS * 2)
        runCurrent()

        assertEquals(listOf(Alice, UserSearchDto(id = 11, pseudo = "Bob")), state.value.mentionSuggestions)
        assertEquals(emptyList<String>(), searches)
    }

    @Test
    fun aTypedMentionIsSearchedOnceTheReaderPauses() = runTest {
        searchResults = listOf(Alice)
        val editor = backgroundScope.editor()

        editor.setDraft("@A")
        advanceTimeBy(SEARCH_PAUSE_MILLIS / 2)
        editor.setDraft("@Al")
        advanceTimeBy(SEARCH_PAUSE_MILLIS - 1)
        runCurrent()
        assertEquals(emptyList<String>(), searches)

        advanceTimeBy(SEARCH_PAUSE_MILLIS * 2)
        runCurrent()
        assertEquals(listOf("Al"), searches)
        assertEquals(listOf(Alice), state.value.mentionSuggestions)
    }

    @Test
    fun leavingTheMentionClearsTheSuggestions() = runTest {
        state.value = PassageSocialUiState(mentionSuggestions = listOf(Alice))
        val editor = backgroundScope.editor()

        editor.setDraft("Merci")

        assertEquals(emptyList<UserSearchDto>(), state.value.mentionSuggestions)
    }

    @Test
    fun aPickedMentionReplacesTheQueryAndIsSentWhileItStaysInTheText() = runTest {
        val editor = backgroundScope.editor()
        editor.setDraft("Merci @Al")

        editor.pickMention(Alice)

        assertEquals("Merci @Alice ", state.value.draft)
        assertEquals(emptyList<UserSearchDto>(), state.value.mentionSuggestions)
        assertEquals(listOf(Alice.id), editor.mentionedUserIds("Merci @Alice"))
        assertEquals(emptyList<Long>(), editor.mentionedUserIds("Merci"))
    }

    @Test
    fun answeringSomeoneElseOnAnEmptyDraftMentionsThem() = runTest {
        val editor = backgroundScope.editor()
        val target = commentBy(2, userId = 11, pseudo = "Bob")

        editor.startReply(target)

        assertEquals("@Bob ", state.value.draft)
        assertEquals(target, state.value.replyTo)
        assertEquals(listOf(11L), editor.mentionedUserIds("@Bob d'accord"))
    }

    @Test
    fun answeringOnAStartedDraftOrOneselfKeepsTheDraft() = runTest {
        val editor = backgroundScope.editor()
        editor.setDraft("Déjà commencé")

        editor.startReply(commentBy(2, userId = 11, pseudo = "Bob"))
        assertEquals("Déjà commencé", state.value.draft)

        editor.setDraft("")
        editor.startReply(commentBy(3, userId = 12, pseudo = "Moi", mine = true))
        assertEquals("", state.value.draft)
        assertEquals(emptyList<Long>(), editor.mentionedUserIds("@Bob @Moi"))
    }

    @Test
    fun discardingForgetsTheMentionsAndThePendingSearch() = runTest {
        val editor = backgroundScope.editor()
        editor.pickMention(Alice)
        editor.setDraft("@Alice @Bo")

        editor.discard()
        advanceTimeBy(SEARCH_PAUSE_MILLIS * 2)
        runCurrent()

        assertEquals(emptyList<String>(), searches)
        assertEquals(emptyList<Long>(), editor.mentionedUserIds("@Alice"))
    }
}
