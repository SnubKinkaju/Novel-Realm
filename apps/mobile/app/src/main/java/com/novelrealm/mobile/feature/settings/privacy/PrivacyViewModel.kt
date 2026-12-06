package com.novelrealm.mobile.feature.settings.privacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.client.model.SocialPreferencesRequest
import com.novelrealm.client.model.SocialPreferencesResponse
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class PrivacyUiState(
    val preferences: SocialPreferencesResponse? = null,
    val memberId: Long? = null,
    val shelves: List<ShelfRowResponse>? = null,
    val busy: Boolean = false,
    val savedShelves: Boolean = false,
    val error: ApiResult.Error? = null,
)

internal sealed interface PrivacyAction {
    data class Load(val shelves: Boolean = false) : PrivacyAction
    data class Change(val patch: SocialPreferencesRequest) : PrivacyAction
}

internal class PrivacyViewModel(private val members: MemberRepository, private val filing: ShelfFilingRepository,
    private val users: UserRepository) : ViewModel() {
    private val state = MutableStateFlow(PrivacyUiState())
    val uiState: StateFlow<PrivacyUiState> = state.asStateFlow()

    fun onAction(action: PrivacyAction) {
        if (state.value.busy) return
        state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (action) {
                is PrivacyAction.Load -> load(action.shelves)
                is PrivacyAction.Change -> change(action.patch)
            }

            state.update { it.copy(busy = false) }
        }
    }

    private suspend fun load(withShelves: Boolean) {
        when (val prefs = members.preferences()) {
            is ApiResult.Error -> state.update { it.copy(error = prefs) }
            is ApiResult.Success -> {
                state.update { it.copy(preferences = prefs.data) }

                if (withShelves) loadShelves() else loadMember()
            }
        }
    }

    private suspend fun loadMember() {
        if (state.value.memberId != null) return

        when (val member = users.getMe()) {
            is ApiResult.Error -> state.update { it.copy(error = member) }
            is ApiResult.Success -> state.update { it.copy(memberId = member.data.id) }
        }
    }

    private suspend fun loadShelves() {
        when (val result = filing.summary()) {
            is ApiResult.Error -> state.update { it.copy(error = result) }
            is ApiResult.Success -> state.update { it.copy(shelves = result.data.categories) }
        }
    }

    private suspend fun change(patch: SocialPreferencesRequest) {
        when (val result = members.updatePreferences(patch)) {
            is ApiResult.Error -> state.update { it.copy(error = result) }
            is ApiResult.Success -> state.update {
                it.copy(preferences = result.data, savedShelves = patch.sharedShelfIds != null)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = appContainer()
                PrivacyViewModel(app.memberRepository, app.shelfFilingRepository, app.userRepository)
            }
        }
    }
}
