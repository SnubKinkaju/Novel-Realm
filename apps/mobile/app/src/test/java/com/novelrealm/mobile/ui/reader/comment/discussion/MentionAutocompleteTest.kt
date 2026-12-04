package com.novelrealm.mobile.ui.reader.comment.discussion

import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.repository.account.UserRepository
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private val Carole = UserSearchDto(id = 3, pseudo = "Carole")
private val Participants = listOf(UserSearchDto(id = 2, pseudo = "Bob"))

@OptIn(ExperimentalCoroutinesApi::class)
class MentionAutocompleteTest {

    private val queries = mutableListOf<String>()
    private val userApi = FakeUserApi().apply {
        onSearch = { query ->
            queries += query
            listOf(Carole)
        }
    }

    private val received = mutableListOf<List<UserSearchDto>>()

    @Test
    fun aBareAtOffersTheParticipantsWithoutAnyRequest() = runTest {
        autocomplete().suggest("Salut @") { Participants }

        assertEquals(listOf(Participants), received)
        assertEquals(emptyList<String>(), queries)
    }

    @Test
    fun aDraftWithoutAnAtTokenClearsTheSuggestions() = runTest {
        autocomplete().suggest("Salut") { Participants }

        assertEquals(listOf(emptyList<UserSearchDto>()), received)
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
        val autocomplete = MentionAutocomplete(UserRepository(failingApi), this) { received += it }

        autocomplete.suggest("@Car") { Participants }
        advanceTimeBy(MENTION_SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(listOf(emptyList<UserSearchDto>()), received)
    }

    @Test
    fun aCancelledSearchSuggestsNothing() = runTest {
        val autocomplete = autocomplete()

        autocomplete.suggest("@Car") { Participants }
        autocomplete.cancelSearch()
        advanceTimeBy(MENTION_SEARCH_DEBOUNCE_MILLIS + 1)

        assertEquals(emptyList<List<UserSearchDto>>(), received)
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

    private fun TestScope.autocomplete() = MentionAutocomplete(UserRepository(userApi), this) { received += it }
}
