package com.novelrealm.mobile.feature.settings.blocked

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.account.MemberNotice
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.noticequeue.MemberFeedback
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The list of the blocked members. « Débloquer » takes the row away at once, without a confirmation, and its
 * « Annuler » blocks the member again; the changes reach the server one after the other, in the order of the taps.
 */
class BlockedMembersViewModel(private val relationships: RelationshipRepository) : ViewModel() {
    private val state = MutableStateFlow(BlockedMembersUiState())
    val uiState: StateFlow<BlockedMembersUiState> = state.asStateFlow()
    private val unblocked = mutableMapOf<String, Unblocked>()
    private var changes: Job? = null

    fun onAction(action: BlockedMembersAction) {
        when (action) {
            BlockedMembersAction.More -> state.value.cursor?.takeUnless { state.value.loading }?.let(::load)
            BlockedMembersAction.Load -> load(null)
            is BlockedMembersAction.Unblock -> unblock(action.member)
            is BlockedMembersAction.NoticeHandled -> resolve(action)
        }
    }

    private fun load(cursor: String?) {
        state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val result = relationships.blocked(cursor)) {
                is ApiResult.Error -> state.update { it.copy(loading = false, error = result) }
                is ApiResult.Success -> state.update { current ->
                    val kept = if (cursor == null) emptyList() else current.members
                    current.copy(members = (kept + result.data.items).distinctBy { it.id },
                        cursor = result.data.nextCursor, loading = false)
                }
            }
        }
    }

    private fun unblock(member: MemberSummaryResponse) {
        val index = state.value.members.indexOfFirst { it.id == member.id }

        if (index < 0) return

        val notice = MemberNotice(MemberFeedback.Unblocked(member.pseudo), member.id, MemberCommand.Block)
        unblocked[notice.id] = Unblocked(member, index)
        state.update { it.copy(members = it.members - member, notices = it.notices + notice) }
        send(member.id, MemberCommand.Unblock) {
            restore(notice.id)
            unblocked.remove(notice.id)
            state.update { it.copy(notices = it.notices - notice) }
        }
    }

    private fun resolve(action: BlockedMembersAction.NoticeHandled) {
        val notice = state.value.notices.firstOrNull { it.id == action.id } ?: return
        state.update { it.copy(notices = it.notices - notice) }

        if (action.undo && unblocked.containsKey(notice.id)) {
            restore(notice.id)
            send(unblocked.getValue(notice.id).member.id, MemberCommand.Block) {}
        }

        unblocked.remove(notice.id)
    }

    private fun restore(noticeId: String) {
        val (member, index) = unblocked[noticeId] ?: return

        state.update { current ->
            val members = current.members.filterNot { it.id == member.id }.toMutableList()
            members.add(index.coerceAtMost(members.size), member)
            current.copy(members = members)
        }
    }

    private fun send(memberId: Long, command: MemberCommand, undone: () -> Unit) {
        val previous = changes
        changes = viewModelScope.launch {
            previous?.join()

            val result = relationships.change(memberId, command)

            if (result is ApiResult.Error) {
                undone()
                state.update { it.copy(notices = it.notices + MemberNotice(MemberFeedback.Failure(result))) }
            }
        }
    }

    private data class Unblocked(val member: MemberSummaryResponse, val index: Int)

    companion object {
        val Factory = viewModelFactory {
            initializer { BlockedMembersViewModel(appContainer().relationshipRepository) }
        }
    }
}
