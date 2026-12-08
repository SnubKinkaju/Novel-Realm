package com.novelrealm.mobile.feature.profile.customize

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.SocialPreferencesResponse
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.account.memberMessage
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The choices wait in a draft until the owner saves, with the pseudo and the bio of the same screen; leaving without
 * saving drops them.
 */
class CustomizeViewModel(private val members: MemberRepository, private val users: UserRepository) : ViewModel() {
    private val state = MutableStateFlow(CustomizeUiState())
    val uiState: StateFlow<CustomizeUiState> = state.asStateFlow()

    fun onAction(action: CustomizeAction) {
        when (action) {
            CustomizeAction.Load -> load()
            CustomizeAction.Save -> save()
            else -> state.update { current ->
                if (current.saving) current else current.copy(draft = current.draft?.apply(action), saved = false)
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            val preferences = members.preferences()
            val account = users.getMe()
            val profile = (account as? ApiResult.Success)?.let { members.profile(it.data.id) }
            val pinned = (preferences as? ApiResult.Success)?.data?.pinnedPostId?.let { members.post(it) }
            val failure = listOfNotNull(preferences, account, profile).filterIsInstance<ApiResult.Error>().firstOrNull()

            state.update {
                it.loaded((preferences as? ApiResult.Success)?.data).copy(
                    profile = (profile as? ApiResult.Success)?.data ?: it.profile,
                    pinned = (pinned as? ApiResult.Success)?.data, error = failure?.memberMessage())
            }
        }
    }

    private fun save() {
        val current = state.value

        if (current.saving) return

        val changes = current.changes ?: return state.update { it.copy(saved = true) }

        state.update { it.copy(saving = true, saved = false, error = null) }
        viewModelScope.launch {
            when (val result = members.updatePreferences(changes)) {
                is ApiResult.Success -> state.update {
                    it.copy(preferences = result.data, draft = CustomizeDraft.of(result.data), saving = false,
                        saved = true)
                }
                is ApiResult.Error -> state.update { it.copy(saving = false, error = result.memberMessage()) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { CustomizeViewModel(appContainer().memberRepository, appContainer().userRepository) }
        }
    }
}

/** Fresh preferences from the server, under the draft the owner is still working on. */
private fun CustomizeUiState.loaded(fresh: SocialPreferencesResponse?): CustomizeUiState {
    fresh ?: return this

    val base = preferences?.let(CustomizeDraft::of)
    val next = CustomizeDraft.of(fresh)
    val kept = if (base == null || draft == null) next else draft.rebase(base, next)

    return copy(preferences = fresh, draft = kept)
}
