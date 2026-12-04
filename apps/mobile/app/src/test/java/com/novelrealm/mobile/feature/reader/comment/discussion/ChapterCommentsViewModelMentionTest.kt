package com.novelrealm.mobile.feature.reader.comment.discussion

import com.novelrealm.client.model.UserSearchResponse
import com.novelrealm.mobile.core.data.account.FakeUserApi
import com.novelrealm.mobile.core.data.account.mentionCandidate
import com.novelrealm.mobile.core.data.account.userRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

private val Carole = mentionCandidate(id = 3, pseudo = "Carole")
private val Participants = listOf(mentionCandidate(id = 2, pseudo = "Bob"))

@OptIn(ExperimentalCoroutinesApi::class)
class ChapterCommentsViewModelMentionTest {

    private val queries = mutableListOf<String>()
    private val userApi = FakeUserApi().apply {
        onSearch = { query ->
            queries += query
            listOf(Carole)
        }
    }

    private val received = mutableListOf<List<UserSearchResponse>>()

    @Test
    fun aBareAtOffersTheParticipantsWithoutAnyRequest() = runTest {
        autocomplete().suggest("Salut @") { Participants }

        assertEquals(listOf(Participants), received)
        assertEquals(emptyList<String>(), queries)
    }

    @Test
    fun aDraftWithoutAnAtTokenClearsTheSuggestions() = runTest {
        autocomplete().suggest("Salut") { Participants }

        assertEquals(listOf(emptyList<UserSearchResponse>()), received)
    }

    @Test
    fun aNameIsSearchedOnlyOnceTypingPauses() = runTest {
        val autocomplete = autocomplete()

        autocomplete.suggest("@C") { Participants }
        advanceTimeBy(MENTION_SEARCH_DEBOUNCE_MILLIS / 2)
        autocomplete.suggest("@Car") { Participants }
        advanceTimeBy(MENTION_SEARCH_DEBOUNCE_MILLIS)
        runCurrent()

        assertEquals(listOf("Car"), queries)
        assertEquals(listOf(listOf(Carole)), received)
    }

    @Test
    fun aFailedSearchSuggestsNobody() = runTest {
        val failingApi = FakeUserApi().apply { onSearch = { throw IOException("offline") } }
        val autocomplete = MentionAutocomplete(userRepository(userApi = failingApi), this) { received += it }

        autocomplete.suggest("@Car") { Participants }
        advanceTimeBy(MENTION_SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(listOf(emptyList<UserSearchResponse>()), received)
    }

    @Test
    fun aCancelledSearchSuggestsNothing() = runTest {
        val autocomplete = autocomplete()

        autocomplete.suggest("@Car") { Participants }
        autocomplete.cancelSearch()
        advanceTimeBy(MENTION_SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(emptyList<List<UserSearchResponse>>(), received)
    }

    @Test
    fun onlyTheMentionsStillInTheTextAreSent() = runTest {
        val autocomplete = autocomplete()

        autocomplete.remember(2, "Bob")
        autocomplete.remember(3, "Carole")

        assertEquals(listOf(3L), autocomplete.mentionedUserIds("Merci @Carole"))

        autocomplete.forget()

        assertEquals(emptyList<Long>(), autocomplete.mentionedUserIds("Merci @Carole"))
    }

    private fun TestScope.autocomplete() =
        MentionAutocomplete(userRepository(userApi = userApi), this) { received += it }
}
