package com.novelrealm.mobile.feature.messages.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.MentionSuggestionResponse
import com.novelrealm.mobile.core.data.messages.MessageDirectoryRepository
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.mentionpicker.MentionSuggestionsUiState
import com.novelrealm.mobile.core.ui.mentionpicker.narrowSuggestions
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private const val SHOWN = 5

/** The people an « @ » of the composer suggests: the other member first, then the ones the reader follows. */
internal fun mentionSuggestions(peer: DirectMemberResponse, following: List<DirectMemberResponse>, query: String):
    List<MentionSuggestionResponse> {
    val people = (listOf(peer) + following).distinctBy { it.id }
        .map { MentionSuggestionResponse(it.avatarUrl, it.id, it.pseudo, null) }
    val narrowed = narrowSuggestions(people, query)
    val peerFirst = narrowed.sortedBy { it.id != peer.id }

    return peerFirst.take(SHOWN)
}

internal sealed interface MessageMentionsAction {
    data class Query(val query: String?, val peer: DirectMemberResponse) : MessageMentionsAction
}

internal class MessageMentionsViewModel(private val directory: MessageDirectoryRepository) : ViewModel() {
    private val state = MutableStateFlow(MentionSuggestionsUiState.Closed)
    val uiState: StateFlow<MentionSuggestionsUiState> = state
    private var job: Job? = null

    fun onAction(action: MessageMentionsAction) {
        when (action) {
            is MessageMentionsAction.Query -> search(action.query, action.peer)
        }
    }

    private fun search(query: String?, peer: DirectMemberResponse) {
        job?.cancel()

        if (query.isNullOrEmpty()) {
            state.value = MentionSuggestionsUiState.Closed

            return
        }

        state.value = MentionSuggestionsUiState(query, mentionSuggestions(peer, emptyList(), query), loading = true)
        job = viewModelScope.launch {
            val following = directory.following(query).dataOrNull()?.items.orEmpty()
                .map { DirectMemberResponse(avatarUrl = it.avatarUrl, id = it.id, pseudo = it.pseudo) }
            state.value = MentionSuggestionsUiState(query, mentionSuggestions(peer, following, query))
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer {
            MessageMentionsViewModel(appContainer().messageDirectoryRepository)
        } }
    }
}
