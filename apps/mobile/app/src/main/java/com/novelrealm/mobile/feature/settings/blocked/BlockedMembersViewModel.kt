package com.novelrealm.mobile.feature.settings.blocked

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.mobile.core.data.account.MemberCommand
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

/** Unblocks members in tap order and restores a row if its request fails. */
class BlockedMembersViewModel(private val relationships: RelationshipRepository) : ViewModel() {
    private val state = MutableStateFlow(BlockedMembersUiState())
    val uiState: StateFlow<BlockedMembersUiState> = state.asStateFlow()
    private var changes: Job? = null

    fun onAction(action: BlockedMembersAction) {
        when (action) {
            BlockedMembersAction.More -> state.value.cursor?.takeUnless { state.value.loading }?.let(::load)
            BlockedMembersAction.Load -> load(null)
            is BlockedMembersAction.Unblock -> unblock(action.member)
            is BlockedMembersAction.NoticeHandled -> state.update { current ->
                current.copy(notices = current.notices.filterNot { it.id == action.id })
            }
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

        state.update { it.copy(members = it.members - member) }

        val previous = changes
        changes = viewModelScope.launch {
            previous?.join()

            val result = relationships.change(member.id, MemberCommand.Unblock)

            if (result is ApiResult.Error) restore(member, index, result)
        }
    }

    private fun restore(member: MemberSummaryResponse, index: Int, error: ApiResult.Error) {
        val notice = MemberFeedback(error)

        state.update { current ->
            val members = current.members.filterNot { it.id == member.id }.toMutableList()
            members.add(index.coerceAtMost(members.size), member)
            current.copy(members = members, notices = current.notices + notice)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { BlockedMembersViewModel(appContainer().relationshipRepository) }
        }
    }
}
