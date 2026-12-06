package com.novelrealm.mobile.feature.profile.pinning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.SocialPostKind
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MAX_PAGES = 10

/** [quotes] is null while loading; [done] closes the picker once the choice is saved. */
data class PinnedQuoteUiState(
    val quotes: List<SocialPostResponse>? = null,
    val pinned: Long? = null,
    val busy: Boolean = false,
    val done: Boolean = false,
    val error: ApiResult.Error? = null,
)

sealed interface PinnedQuoteAction {
    data object Load : PinnedQuoteAction

    /** A null post unpins. */
    data class Choose(val postId: Long?) : PinnedQuoteAction
}

class PinnedQuoteViewModel(private val members: MemberRepository, private val users: UserRepository) : ViewModel() {
    private val state = MutableStateFlow(PinnedQuoteUiState())
    val uiState: StateFlow<PinnedQuoteUiState> = state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun onAction(action: PinnedQuoteAction) {
        when (action) {
            PinnedQuoteAction.Load -> viewModelScope.launch { load() }
            is PinnedQuoteAction.Choose -> choose(action.postId)
        }
    }

    private suspend fun load() {
        state.update { it.copy(error = null) }

        val preferences = members.preferences()
        val account = users.getMe()

        if (preferences is ApiResult.Error) return state.update { it.copy(error = preferences) }

        if (account is ApiResult.Error) return state.update { it.copy(error = account) }

        val pinned = (preferences as ApiResult.Success).data.pinnedPostId

        when (val quotes = publishedQuotes((account as ApiResult.Success).data.id)) {
            is ApiResult.Error -> state.update { it.copy(error = quotes) }
            is ApiResult.Success -> state.update { it.copy(quotes = quotes.data, pinned = pinned) }
        }
    }

    /** The member's publications, read to their end, keep the quotes only: the only ones that can be pinned. */
    private suspend fun publishedQuotes(memberId: Long): ApiResult<List<SocialPostResponse>> {
        val quotes = mutableListOf<SocialPostResponse>()
        var cursor: String? = null
        var pages = 0

        do {
            val page = when (val result = members.posts(memberId, cursor)) {
                is ApiResult.Error -> return result
                is ApiResult.Success -> result.data
            }

            quotes += page.items.filter { it.kind == SocialPostKind.QUOTE }
            cursor = page.nextCursor
            pages++
        } while (cursor != null && pages < MAX_PAGES)

        return ApiResult.Success(quotes)
    }

    private fun choose(postId: Long?) {
        if (state.value.busy) return

        state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = members.pin(postId)
            state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(busy = false, pinned = postId, done = true)
                    is ApiResult.Error -> it.copy(busy = false, error = result)
                }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { PinnedQuoteViewModel(appContainer().memberRepository, appContainer().userRepository) }
        }
    }
}
