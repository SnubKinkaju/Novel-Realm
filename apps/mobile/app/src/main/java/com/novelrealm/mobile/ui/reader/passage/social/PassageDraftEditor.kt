package com.novelrealm.mobile.ui.reader.passage.social

import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.passage.PassageCommentDto
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.ui.mention.activeMentionQuery
import com.novelrealm.mobile.ui.mention.applyMention
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MENTION_SEARCH_DELAY_MILLIS = 250L

private const val MENTION_TRIGGER = "@"

/**
 * The draft of the open thread: its text, spoiler flag, reply target and mentions, and the reader shown at the head of
 * the composer. It edits its share of the state that [PassageSocialViewModel] owns.
 */
class PassageDraftEditor internal constructor(
    private val state: MutableStateFlow<PassageSocialUiState>,
    private val scope: CoroutineScope,
    private val userRepository: UserRepository,
) {

    /** The mentions picked among the suggestions: user id to the pseudo inserted in the text. */
    private var pickedMentions: Map<Long, String> = emptyMap()

    private var mentionSearchJob: Job? = null

    init {
        // Without the reader's profile the composer shows the initial of the pseudo: a failure is not worth reporting.
        scope.launch {
            userRepository.getMe().dataOrNull()?.let { me ->
                state.update { it.copy(myAvatarUrl = me.avatarUrl, myPseudo = me.pseudo) }
            }
        }
    }

    fun setDraft(draft: String) {
        state.update { it.copy(draft = draft) }
        refreshMentionSuggestions(draft)
    }

    fun insertMentionTrigger() {
        val draft = state.value.draft
        val needsSpace = draft.isNotEmpty() && !draft.endsWith(" ") && !draft.endsWith("\n")

        setDraft(draft + if (needsSpace) " $MENTION_TRIGGER" else MENTION_TRIGGER)
    }

    fun toggleSpoiler() = state.update { it.copy(spoiler = !it.spoiler) }

    fun pickMention(user: UserSearchDto) {
        pickedMentions = pickedMentions + (user.id to user.pseudo)
        state.update { it.copy(draft = applyMention(it.draft, user.pseudo), mentionSuggestions = emptyList()) }
    }

    /**
     * Targets [comment], which may be a reply: the server attaches the answer to the root of the thread. Answering
     * someone else on an empty draft mentions them, since only the author of the root would be notified otherwise.
     */
    fun startReply(comment: PassageCommentDto) {
        val author = comment.asMentionCandidate()?.takeIf { state.value.draft.isEmpty() }

        if (author != null) pickedMentions = pickedMentions + (author.id to author.pseudo)
        state.update { current ->
            val draft = if (author != null) "$MENTION_TRIGGER${author.pseudo} " else current.draft
            current.copy(replyTo = comment, draft = draft, error = null)
        }
    }

    fun cancelReply() = state.update { it.copy(replyTo = null) }

    /** The users picked as mentions whose `@pseudo` is still in [body]: a mention erased from the text is not sent. */
    internal fun mentionedUserIds(body: String): List<Long> =
        pickedMentions.filterValues { pseudo -> body.contains("$MENTION_TRIGGER$pseudo") }.keys.toList()

    /** Forgets the mentions and drops a search still running, whose answer would refill the emptied suggestions. */
    internal fun discard() {
        pickedMentions = emptyMap()
        mentionSearchJob?.cancel()
    }

    /** A lone `@` offers the people of the open thread without a request, as the discussion of the chapter does. */
    private fun refreshMentionSuggestions(draft: String) {
        mentionSearchJob?.cancel()
        val query = activeMentionQuery(draft)

        when {
            query == null -> state.update { it.copy(mentionSuggestions = emptyList()) }
            query.isBlank() -> state.update { it.copy(mentionSuggestions = it.thread.participants()) }
            else -> mentionSearchJob = scope.launch {
                delay(MENTION_SEARCH_DELAY_MILLIS)
                val suggestions = userRepository.search(query).dataOrNull().orEmpty()
                state.update { it.copy(mentionSuggestions = suggestions) }
            }
        }
    }
}
