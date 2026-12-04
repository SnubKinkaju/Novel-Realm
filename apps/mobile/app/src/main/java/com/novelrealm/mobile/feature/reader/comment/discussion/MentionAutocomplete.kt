package com.novelrealm.mobile.feature.reader.comment.discussion

import com.novelrealm.client.model.UserSearchResponse
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.mention.activeMentionQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val MENTION_SEARCH_DEBOUNCE_MILLIS = 250L

/**
 * The `@` autocompletion of a composer, of the chapter discussion or of a passage thread. It remembers whom each picked
 * pseudo designates; on sending, only the mentions whose `@pseudo` is still in the text leave, so erasing a mention
 * from the draft is enough to remove it.
 */
internal class MentionAutocomplete(
    private val userRepository: UserRepository,
    private val scope: CoroutineScope,
    private val onSuggestions: (List<UserSearchResponse>) -> Unit,
) {
    private var pickedMentions: Map<Long, String> = emptyMap()
    private var searchJob: Job? = null

    fun remember(userId: Long, pseudo: String) {
        pickedMentions = pickedMentions + (userId to pseudo)
    }

    fun forget() {
        pickedMentions = emptyMap()
    }

    fun cancelSearch() {
        searchJob?.cancel()
    }

    /** The users picked whose `@pseudo` is still in [body]; the server checks them again. */
    fun mentionedUserIds(body: String): List<Long> =
        pickedMentions.filterValues { pseudo -> body.contains("@$pseudo") }.keys.toList()

    /**
     * Suggests for the `@` token at the end of [draft]. A bare `@` offers the [participants] of the discussion, the
     * people the reader is most likely talking to; a name is searched on the server once typing pauses, each keystroke
     * cancelling the previous search so that the server does not get one request per letter.
     */
    fun suggest(draft: String, participants: () -> List<UserSearchResponse>) {
        cancelSearch()

        val query = activeMentionQuery(draft)

        when {
            query == null -> onSuggestions(emptyList())
            query.isBlank() -> onSuggestions(participants())
            else -> searchJob = scope.launch {
                delay(MENTION_SEARCH_DEBOUNCE_MILLIS)
                onSuggestions(searchUsers(query))
            }
        }
    }

    private suspend fun searchUsers(query: String): List<UserSearchResponse> =
        when (val result = userRepository.search(query)) {
            is ApiResult.Success -> result.data
            is ApiResult.Error -> emptyList()
        }
}
