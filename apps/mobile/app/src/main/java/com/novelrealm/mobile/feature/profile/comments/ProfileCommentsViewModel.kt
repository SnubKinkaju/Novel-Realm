package com.novelrealm.mobile.feature.profile.comments

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.MemberCommentKind
import com.novelrealm.client.model.MemberCommentResponse
import com.novelrealm.mobile.core.data.account.memberMessage
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.profile.ProfileContentRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.profile.content.ProfileTabKey
import com.novelrealm.mobile.feature.profile.paging.ProfilePager
import com.novelrealm.mobile.feature.profile.paging.ProfileSlice
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The comments of a member, under chapters and on passages, as their profile lists them. A comment past the viewer's
 * progress arrives without its text and opens on demand. The owner deletes one by the route of its kind, after a moment
 * to undo it.
 */
class ProfileCommentsViewModel(
    handle: SavedStateHandle,
    private val content: ProfileContentRepository,
    private val chapterComments: CommentRepository,
    private val passageComments: PassageRepository,
) : ViewModel() {
    private val member = ProfileTabKey.from(handle)
    private val pager = ProfilePager(viewModelScope, { comment: MemberCommentResponse -> comment.rowId }) { cursor ->
        when (val result = content.comments(member.memberId, member.preview, cursor)) {
            is ApiResult.Error -> result
            is ApiResult.Success -> ApiResult.Success(ProfileSlice(result.data.items, result.data.nextCursor))
        }
    }

    private val local = MutableStateFlow(ProfileCommentsUiState(owner = member.owner))

    val uiState: StateFlow<ProfileCommentsUiState> =
        combine(local, pager.page) { state, page -> state.copy(page = page) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, local.value)

    init {
        pager.load(true)
    }

    fun onAction(action: ProfileCommentsAction) {
        when (action) {
            is ProfileCommentsAction.Load -> pager.load(action.first)
            is ProfileCommentsAction.Reveal -> reveal(action.comment)
            is ProfileCommentsAction.Delete -> stageRemoval(action.comment)
            is ProfileCommentsAction.Resolve -> resolve(action.key, action.undo)
            ProfileCommentsAction.MessageShown -> local.update { it.copy(message = null) }
            is ProfileCommentsAction.Open, is ProfileCommentsAction.OpenNovel, is ProfileCommentsAction.OpenMember,
            ProfileCommentsAction.Customize -> Unit
        }
    }

    private fun stageRemoval(comment: MemberCommentResponse) {
        if (!member.owner) return

        local.update { if (comment in it.removals) it else it.copy(removals = it.removals + comment) }
    }

    private fun reveal(comment: MemberCommentResponse) {
        pager.reveal(comment.rowId) { content.revealComment(member.memberId, comment.kind, comment.id) }
    }

    private fun resolve(key: String, undo: Boolean) {
        val comment = local.value.removals.firstOrNull { it.rowKey == key } ?: return
        local.update { it.copy(removals = it.removals - comment) }

        if (undo) return

        viewModelScope.launch {
            val result = withContext(NonCancellable) {
                if (comment.kind == MemberCommentKind.PASSAGE) passageComments.delete(comment.id)
                else chapterComments.delete(comment.id)
            }

            when (result) {
                is ApiResult.Success -> pager.change { items -> items.filterNot { it.rowId == comment.rowId } }
                is ApiResult.Error -> local.update { it.copy(message = result.memberMessage()) }
            }
        }
    }

    companion object {
        internal fun factory(member: ProfileTabKey) = viewModelFactory {
            initializer {
                val container = appContainer()
                ProfileCommentsViewModel(member.handle(), container.profileContentRepository,
                    container.commentRepository, container.passageRepository)
            }
        }
    }
}
