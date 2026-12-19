package com.novelrealm.mobile.feature.messages.people

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.mobile.core.ui.mentionpicker.MentionSuggestions

/** The suggestions above the field while an « @ » followed by a letter is typed; there is no mention button. */
@Composable
internal fun MessageMentionsPanel(lookup: MentionLookup, onPick: (DirectMemberResponse) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MessageMentionsViewModel = viewModel(factory = MessageMentionsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val peer = lookup.peer

    SideEffect(lookup.query, peer.id) { viewModel.onAction(MessageMentionsAction.Query(lookup.query, peer)) }
    MentionSuggestions(state, { member ->
        onPick(DirectMemberResponse(avatarUrl = member.avatarUrl, id = member.id, pseudo = member.pseudo))
    }, { viewModel.onAction(MessageMentionsAction.Query(null, peer)) }, modifier)
}

/** What the suggestions answer: the [query] typed after the « @ », or none, in the conversation with [peer]. */
internal data class MentionLookup(val query: String?, val peer: DirectMemberResponse)
