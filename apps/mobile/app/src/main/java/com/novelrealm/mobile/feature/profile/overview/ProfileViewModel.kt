package com.novelrealm.mobile.feature.profile.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.account.MemberNotice
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.messages.MessageDirectoryRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.noticequeue.MemberFeedback
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_GONE
import java.net.HttpURLConnection.HTTP_NOT_FOUND

class ProfileViewModel(
    handle: SavedStateHandle,
    private val members: MemberRepository,
    private val relationships: RelationshipRepository,
    private val users: UserRepository,
    private val preferences: PreferencesStore,
    private val directory: MessageDirectoryRepository? = null,
) : ViewModel() {
    private val requestedId = handle.get<Long>("userId")
    private val preview = handle.get<Boolean>("preview") == true
    private val state = MutableStateFlow(initialState(handle.get<Boolean>("fromConversation") == true))
    val uiState: StateFlow<ProfileUiState> = state.asStateFlow()
    private var read: Job? = null

    init {
        if (requestedId != null && !preview) viewModelScope.launch {
            relationships.reportedMembers.collect { id ->
                if (id == requestedId) {
                    read?.cancel()
                    state.update { it.copy(profile = null, loading = true, error = null) }
                }
            }
        }
    }

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.Refresh -> if (!state.value.busy) refresh()
            ProfileAction.Pull -> if (!state.value.busy) {
                state.update { it.copy(refreshing = true) }
                refresh()
            }
            is ProfileAction.Change -> state.value.profile?.member?.id?.let { change(it, action.command) }
            is ProfileAction.NoticeHandled -> resolve(action)
            ProfileAction.CloseSimilar -> state.update { it.copy(similar = false) }
        }
    }

    private fun refresh() {
        read?.cancel()
        state.update { it.copy(loading = true, error = null) }
        read = viewModelScope.launch {
            val candidate = requestedId?.takeUnless { preview }
                ?.let { id -> directory?.let { async { it.candidate(id) } } }
            val result = requestedId?.let { members.profile(it, preview) } ?: ownProfile()
            finishRead(result)

            (candidate?.await() as? ApiResult.Success)?.let { found -> state.update { it.copy(reach = found.data) } }
        }
    }

    /** The own profile this process last read shows at once, before the first refresh, as Mihon draws its library. */
    private fun initialState(fromConversation: Boolean): ProfileUiState {
        val remembered = members.lastOwnProfile().takeIf { requestedId == null && !preview }

        return ProfileUiState(profile = remembered, loading = remembered == null, preview = preview,
            fromConversation = fromConversation)
    }

    /**
     * The id kept at sign-in lets the profile leave with the account rather than after it; a session that predates it
     * reads the account first.
     */
    private suspend fun ownProfile(): ApiResult<MemberProfileResponse> {
        val known = members.ownId()
            ?: return when (val account = account()) {
                is ApiResult.Error -> account
                is ApiResult.Success -> members.profile(account.data.id, preview)
            }

        viewModelScope.launch { account() }

        return members.profile(known, preview)
    }

    private suspend fun account(): ApiResult<UserResponse> = users.getMe().also { account ->
        if (account is ApiResult.Success) preferences.hydrateAccount(account.data.id, account.data.preferences)
    }

    private fun finishRead(result: ApiResult<MemberProfileResponse>) {
        state.update { current ->
            when (result) {
                is ApiResult.Success -> current.copy(profile = result.data, loading = false, refreshing = false,
                    unavailable = false, error = null)
                is ApiResult.Error -> {
                    val unavailable = result.code in setOf(HTTP_FORBIDDEN, HTTP_NOT_FOUND, HTTP_GONE)
                    current.copy(profile = current.profile.takeUnless { unavailable }, loading = false,
                        refreshing = false, unavailable = unavailable, error = result)
                }
            }
        }
    }

    private fun change(id: Long, command: MemberCommand, undoing: Boolean = false) {
        if (preview || state.value.busy) return

        read?.cancel()
        state.update { it.copy(busy = true, loading = false) }
        viewModelScope.launch {
            when (val result = relationships.change(id, command)) {
                is ApiResult.Error -> {
                    state.update {
                        it.copy(busy = false, notices = it.notices + MemberNotice(MemberFeedback.Failure(result)))
                    }

                    refresh()
                }
                is ApiResult.Success -> {
                    state.update { it.afterCommand(id, command, result.data, undoing) }
                    refresh()
                }
            }
        }
    }

    private fun resolve(action: ProfileAction.NoticeHandled) {
        val notice = state.value.notices.firstOrNull { it.id == action.id } ?: return
        state.update { it.copy(notices = it.notices - notice) }

        if (action.undo && notice.undo != null && notice.memberId != null) {
            change(notice.memberId, notice.undo, undoing = true)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ProfileViewModel(createSavedStateHandle(), container.memberRepository, container.relationshipRepository,
                    container.userRepository, container.preferencesStore, container.messageDirectoryRepository)
            }
        }
    }
}
