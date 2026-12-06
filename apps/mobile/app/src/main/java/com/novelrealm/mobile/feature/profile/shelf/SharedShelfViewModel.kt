package com.novelrealm.mobile.feature.profile.shelf

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.profile.paging.ProfilePager
import com.novelrealm.mobile.feature.profile.paging.ProfileSlice
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface SharedShelfAction {
    data class Load(val first: Boolean) : SharedShelfAction
}

class SharedShelfViewModel(handle: SavedStateHandle, members: MemberRepository, display: LibraryDisplayStore) :
    ViewModel() {
    private val layout = display.read().layout
    private val memberId = checkNotNull(handle.get<Long>("userId"))
    private val shelfId = checkNotNull(handle.get<Long>("shelfId"))
    private val pager = ProfilePager(viewModelScope, ShowcaseNovelResponse::id) { cursor ->
        when (val result = members.shelf(memberId, shelfId, cursor)) {
            is ApiResult.Error -> result
            is ApiResult.Success -> ApiResult.Success(ProfileSlice(result.data.items, result.data.nextCursor))
        }
    }

    val uiState: StateFlow<SharedShelfUiState> = pager.page.map { SharedShelfUiState(it, layout) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SharedShelfUiState(pager.page.value, layout))

    fun onAction(action: SharedShelfAction) {
        when (action) {
            is SharedShelfAction.Load -> pager.load(action.first)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                SharedShelfViewModel(createSavedStateHandle(), container.memberRepository,
                    container.libraryDisplayStore)
            }
        }
    }
}
