package com.novelrealm.mobile.feature.messages.compose

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.MessagingCandidateResponse
import com.novelrealm.client.model.MessagingReach
import com.novelrealm.mobile.core.data.messages.ConversationRepository
import com.novelrealm.mobile.core.data.messages.Mailbox
import com.novelrealm.mobile.core.data.messages.MessageDirectoryRepository
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.messages.chrome.wording
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SEARCH_DELAY = 250L
private const val RECENT_COUNT = 5

internal data class NewMessageUiState(
    val query: String = "",
    val recents: List<DirectConversationResponse> = emptyList(),
    val recentDetails: Map<Long, MessagingCandidateResponse> = emptyMap(),
    val candidates: List<MessagingCandidateResponse> = emptyList(),
    val next: String? = null,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: UiText? = null,
)

/** One line of the picker: a section title, or a person with what writing to them would meet. */
internal sealed interface NewMessageRow {
    val key: String

    data class Header(val id: String, val title: UiText) : NewMessageRow {
        override val key = "header-$id"
    }

    data class Person(val id: Long, val pseudo: String, val avatarUrl: String?, val conversationId: Long,
        val bio: String? = null, val followsYou: Boolean = false, val reach: MessagingReach? = null,
        val following: Boolean = false) : NewMessageRow {
        override val key = "person-$id"
        val enabled get() = reach != MessagingReach.CLOSED
        val toRequests get() = reach == MessagingReach.REQUEST

        /** Where the message would go when it would not simply arrive, else the relation, else the bio. */
        val line: UiText? get() = when (reach) {
            MessagingReach.REQUEST -> UiText.Resource(R.string.messages_compose_request_delivery_state)
            MessagingReach.CLOSED -> UiText.Resource(R.string.messages_compose_cannot_receive_state)
            else -> relation ?: bio?.trim()?.takeIf { it.isNotEmpty() }?.let { UiText.Raw(it) }
        }

        private val relation: UiText? get() = when {
            following && followsYou -> UiText.Resource(R.string.messages_compose_mutual_follow_state)
            followsYou -> UiText.Resource(R.string.messages_compose_follows_you_state)
            following -> UiText.Resource(R.string.messages_compose_following_state)
            else -> null
        }
    }
}

/** « Récents » then « Abonnements » before typing, without anyone twice; one list of results while typing. */
internal fun NewMessageUiState.rows(): List<NewMessageRow> {
    val people = candidates.map { it.person() }

    if (query.isNotBlank()) return people

    val recent = recents.filterNot { it.member.deleted }.map { chat ->
        recentDetails[chat.member.id]?.person()?.copy(conversationId = chat.id)
            ?: NewMessageRow.Person(chat.member.id, chat.member.pseudo, chat.member.avatarUrl, chat.id)
    }

    val seen = recent.mapTo(mutableSetOf()) { it.id }
    val following = people.filterNot { it.id in seen }

    return buildList {
        if (recent.isNotEmpty()) add(NewMessageRow.Header("recent",
            UiText.Resource(R.string.messages_compose_recents_header)))
        addAll(recent)

        if (following.isNotEmpty()) add(NewMessageRow.Header("following",
            UiText.Resource(R.string.messages_compose_following_header)))
        addAll(following)
    }
}

private fun MessagingCandidateResponse.person() = NewMessageRow.Person(member.id, member.pseudo, member.avatarUrl,
    conversationId ?: 0, bio, followsYou, reach, following)

internal sealed interface NewMessageAction {
    data class Search(val query: String) : NewMessageAction
    data object Retry : NewMessageAction
    data object More : NewMessageAction
}

internal class NewMessageViewModel(private val directory: MessageDirectoryRepository,
    private val conversations: ConversationRepository) : ViewModel() {
    private val state = MutableStateFlow(NewMessageUiState())
    val uiState: StateFlow<NewMessageUiState> = state
    private var job: Job? = null

    init {
        viewModelScope.launch {
            val recents = conversations.list(Mailbox.Inbox, limit = RECENT_COUNT).dataOrNull()?.items.orEmpty()
            state.update { it.copy(recents = recents) }

            val details = recents.filterNot { it.member.deleted }
                .map { async { directory.candidate(it.member.id).dataOrNull() } }.awaitAll()
            state.update { it.copy(recentDetails = details.filterNotNull().associateBy { row -> row.member.id }) }
        }

        load("")
    }

    fun onAction(action: NewMessageAction) {
        when (action) {
            is NewMessageAction.Search -> if (action.query != state.value.query) load(action.query)
            NewMessageAction.Retry -> load(state.value.query)
            NewMessageAction.More -> with(state.value) { if (!loading && !loadingMore && next != null) more() }
        }
    }

    private fun load(query: String) {
        job?.cancel()
        state.update { it.copy(query = query, candidates = emptyList(), next = null, loading = true, error = null) }
        job = viewModelScope.launch {
            if (query.isNotEmpty()) delay(SEARCH_DELAY)

            when (val page = directory.candidates(query)) {
                is ApiResult.Success -> state.update {
                    it.copy(candidates = page.data.items, next = page.data.nextCursor, loading = false)
                }
                is ApiResult.Error -> state.update { it.copy(loading = false, error = page.wording()) }
            }
        }
    }

    private fun more() {
        val current = state.value
        state.update { it.copy(loadingMore = true) }
        job = viewModelScope.launch {
            val page = directory.candidates(current.query, current.next).dataOrNull()
            state.update {
                if (page == null) it.copy(loadingMore = false)
                else it.copy(candidates = (it.candidates + page.items).distinctBy { row -> row.member.id },
                    next = page.nextCursor, loadingMore = false)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer {
            val container = appContainer()
            NewMessageViewModel(container.messageDirectoryRepository, container.conversationRepository)
        } }
    }
}
