package com.novelrealm.mobile.feature.socialfeed.interaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ReportReason
import com.novelrealm.client.model.SocialReplyResponse
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.publication.PostChange
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.ui.noticequeue.DeferredCommits
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.socialfeed.timeline.feedMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A post and its replies. A heart answers at once and rolls back with a notice if the server refuses it. The deletion
 * of the post or of a reply waits for its « Annuler » to expire, and is sent when the page goes first.
 */
class PostViewModel(private val posts: SocialPublicationRepository, private val members: MemberRepository,
    private val relationships: RelationshipRepository, private val users: UserRepository? = null) : ViewModel() {
    private val state = MutableStateFlow(PostUiState())
    val uiState: StateFlow<PostUiState> = state.asStateFlow()
    private val removals by lazy {
        DeferredCommits<Long>(viewModelScope) { pending -> state.update { it.copy(deleting = pending) } }
    }

    private val replyRemovals by lazy {
        DeferredCommits<IndexedValue<SocialReplyResponse>>(viewModelScope) { pending ->
            state.update { it.copy(removingReplies = pending) }
        }
    }

    private var reacting = false

    init {
        viewModelScope.launch {
            posts.changes.filterIsInstance<PostChange.Removal>().collect { change ->
                state.update { it.afterRemoval(change) }
            }
        }
    }

    fun onAction(action: PostAction) {
        when (action) {
            is PostAction.Withdraw -> removals.stage(action.post.id,
                UiText.Resource(R.string.feed_post_deleted_message)) {
                val delete = PostAction.Moderate(action.post, PostModeration.Delete)

                delete.applyResult(posts.withdrawPost(delete.post.id)) { afterRemoval(it) }
            }
            is PostAction.ResolveWithdrawal -> removals.resolve(action.noticeId, action.undo)
            is PostAction.React -> react(action)
            is PostAction.RemoveReply -> removeReply(action.reply)
            is PostAction.ReplyRemoval -> resolveReplyRemoval(action)
            PostAction.ClearError -> state.update { it.copy(error = null, failed = null) }
            PostAction.ClearNotice -> state.update { it.copy(notice = null) }
            else -> {
                if (state.value.busy) return

                val failed = state.value.failed
                val request = if (failed is PostAction.Reply && action == failed.copy(before = null)) failed else action
                state.update {
                    it.copy(busy = true, sendingReply = request is PostAction.Reply, error = null, failed = null)
                }

                viewModelScope.launch {
                    try {
                        execute(request, request == failed)
                    } finally {
                        state.update { it.copy(busy = false, sendingReply = false) }
                    }
                }
            }
        }
    }

    private suspend fun execute(action: PostAction, retry: Boolean) {
        when (action) {
            is PostAction.Read -> {
                action.applyResult(posts.socialPost(action.id, action.reveal)) { post ->
                    copy(post = excludingPendingReplies(post), revealed = action.reveal,
                        revealedContent = post.content.takeIf { action.reveal })
                }

                viewModelScope.launch { loadMe() }
            }
            else -> write(action, retry)
        }
    }

    private suspend fun write(action: PostAction, retry: Boolean) {
        when (action) {
            is PostAction.Replies -> action.applyResult(
                posts.postReplies(action.id, action.reveal, action.cursor)) { page ->
                copy(replies = (replies + page.items).distinctBy { it.id }, nextCursor = page.nextCursor,
                    repliesLoaded = true)
            }
            is PostAction.Reply -> reply(action)
            is PostAction.Moderate -> action.applyResult(moderate(action, retry)) {
                if (action.command == PostModeration.Delete) this else copy(removed = action.command)
            }
            is PostAction.ReportReply -> {
                val result = posts.reportPost(action.postId, action.reason, action.reply.id)
                action.applyResult(result) { removing(action.reply) }

                if (result is ApiResult.Success) state.value.replyChange(action.reply.id)?.let(posts::announce)
            }
            is PostAction.Publish -> action.applyResult(posts.publishPost(action.key, action.request)) {
                copy(published = it.id)
            }
            else -> Unit
        }
    }

    /** The heart changes on the tap; the server's answer sets the count, or the heart goes back with a notice. */
    private fun react(action: PostAction.React) {
        val before = state.value.post ?: action.post

        if (reacting || before.deleted) return
        reacting = true
        state.update { it.copy(post = before.copy(reacted = !before.reacted,
            reactionCount = (before.reactionCount + if (before.reacted) -1 else 1).coerceAtLeast(0))) }
        viewModelScope.launch {
            val result = posts.postReaction(before.id, before.reacted, action.reveal)
            val (reacted, count) = when (result) {
                is ApiResult.Success -> result.data.reacted to result.data.reactionCount
                is ApiResult.Error -> before.reacted to before.reactionCount
            }

            state.update {
                it.copy(post = it.post?.copy(reacted = reacted, reactionCount = count),
                    notice = UiText.Resource(R.string.feed_like_failed_message).takeIf { result is ApiResult.Error })
            }

            reacting = false
        }
    }

    private suspend fun loadMe() {
        if (state.value.me != null) return

        (users?.getMe() as? ApiResult.Success)?.let { me -> state.update { it.copy(me = me.data) } }
    }

    private suspend fun moderate(action: PostAction.Moderate, retry: Boolean): ApiResult<*> {
        val author = action.post.author.id

        return when (action.command) {
            PostModeration.Mute -> mute(author, retry)
            PostModeration.Block -> relationships.change(author, MemberCommand.Block)
            PostModeration.Report -> posts.reportPost(action.post.id, action.reason ?: ReportReason.OTHER)
            PostModeration.Hide -> posts.hidePost(action.post.id, true)
            PostModeration.Delete -> posts.withdrawPost(action.post.id)
        }
    }

    private suspend fun mute(author: Long, retry: Boolean): ApiResult<*> {
        if (!retry) return relationships.change(author, MemberCommand.Mute)

        return when (val profile = members.profile(author)) {
            is ApiResult.Error -> profile
            is ApiResult.Success ->
                if (profile.data.muted) profile else relationships.change(author, MemberCommand.Mute)
        }
    }

    private suspend fun reply(action: PostAction.Reply) {
        when (val observed = posts.checkReply(action)) {
            is ApiResult.Error -> action.applyResult(observed) { this }
            is ApiResult.Success -> {
                val (before, existing) = observed.data
                val result = existing?.let { ApiResult.Success(it) }
                    ?: posts.replyToPost(action.id, action.reveal, action.body)
                action.copy(before = before).applyResult(result) { row ->
                    copy(replies = (listOf(row) + replies).distinctBy { it.id }, sent = row.id,
                        post = post?.copy(replyCount = post.replyCount + 1))
                }

                if (result is ApiResult.Success) state.value.replyChange()?.let(posts::announce)
            }
        }
    }

    /** The reply leaves at once; the server removes it once its « Annuler » ends, or it comes back with the failure. */
    private fun removeReply(reply: SocialReplyResponse) {
        val index = state.value.replies.indexOfFirst { it.id == reply.id }
        val postId = state.value.post?.id

        if (index < 0 || postId == null) return

        val removed = IndexedValue(index, reply)
        replyRemovals.stage(removed, UiText.Resource(R.string.feed_reply_deleted_message)) {
            val result = posts.removeReply(postId, reply.id)

            when (result) {
                is ApiResult.Error -> state.update { it.restoring(removed).copy(notice = result.feedMessage()) }
                is ApiResult.Success -> state.value.replyChange(reply.id)?.let(posts::announce)
            }
        }

        state.update { it.removing(reply) }
    }

    /** « Annuler » puts the reply back where it was. */
    private fun resolveReplyRemoval(action: PostAction.ReplyRemoval) {
        val removed = state.value.removingReplies.firstOrNull { it.notice.id == action.noticeId }?.key

        if (replyRemovals.resolve(action.noticeId, action.undo) && action.undo && removed != null) {
            state.update { it.restoring(removed) }
        }
    }

    private fun <T> PostAction.applyResult(result: ApiResult<T>, change: PostUiState.(T) -> PostUiState) {
        when (result) {
            is ApiResult.Success -> state.update { it.change(result.data) }
            is ApiResult.Error -> state.update { it.copy(error = result.feedMessage(), failed = this) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val graph = appContainer()
                PostViewModel(graph.socialPublicationRepository, graph.memberRepository, graph.relationshipRepository,
                    graph.userRepository)
            }
        }
    }
}
