package com.novelrealm.mobile.feature.socialfeed.timeline

import com.novelrealm.client.model.ReportReason
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.data.outbox.PostOutboxRepository
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.ui.noticequeue.DeferredCommits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What the Fil acts on besides its pages: the posts, the members, the profile and the post on its way. */
internal data class FeedServices(
    val publications: SocialPublicationRepository,
    val relationships: RelationshipRepository,
    val members: MemberRepository,
    val outbox: PostOutboxRepository,
)

/**
 * The menu of a post in the Fil, with no dialog but « Bloquer ». A removal shows at once and offers « Annuler » for six
 * seconds: a deletion reaches the server only once that time is over, or once the tab goes; a hidden post or a
 * silenced member comes back with a second call.
 */
internal class FeedModeration(
    private val scope: CoroutineScope,
    private val services: FeedServices,
    private val state: StateFlow<FeedUiState>,
    private val change: ((FeedUiState) -> FeedUiState) -> Unit,
) {
    /** What « Annuler » does on a notice, once the hide or the silence it takes back was sent. */
    class Undo(val restore: suspend () -> Unit)

    private val undos = mutableMapOf<String, Undo>()
    private val deletions = DeferredCommits<Long>(scope) { pending -> change { it.copy(deleting = pending) } }
    private var notices = 0

    /** « Impossible d'actualiser le fil » with « Réessayer », which runs [retry]. */
    fun offerRetry(retry: () -> Unit) = say(UiText.Resource(R.string.feed_refresh_failed_message),
        Undo { retry() }, UiText.Resource(R.string.common_retry))

    fun onAction(action: FeedAction) {
        when (action) {
            is FeedAction.Delete -> delete(action.post)
            is FeedAction.Hide -> hide(action.post)
            is FeedAction.Mute -> mute(action.post)
            is FeedAction.Pin -> act({ services.members.pin(action.post.id) }) {
                say(UiText.Resource(R.string.feed_pin_succeeded_message))
            }
            is FeedAction.AskReport -> change { it.copy(reporting = action.post) }
            is FeedAction.Report -> report(action.reason)
            is FeedAction.AskBlock -> change { it.copy(blocking = action.post) }
            FeedAction.Block -> block()
            is FeedAction.Noticed -> noticed(action.id, action.result)
            else -> Unit
        }
    }

    private fun delete(post: SocialPostResponse) {
        deletions.stage(post.id, UiText.Resource(R.string.feed_post_deleted_message)) {
            when (services.publications.withdrawPost(post.id)) {
                is ApiResult.Success -> change { it.withRemoved(post.id, true) }
                is ApiResult.Error -> say(UiText.Resource(R.string.feed_delete_failed_message))
            }
        }
    }

    private fun hide(post: SocialPostResponse) = act({ services.publications.hidePost(post.id, true) }) {
        change { it.withRemoved(post.id, true) }
        say(UiText.Resource(R.string.feed_post_hidden_message), Undo {
            change { it.withRemoved(post.id, false) }
            services.publications.hidePost(post.id, false)
        })
    }

    private fun mute(post: SocialPostResponse) {
        val author = post.author

        act({ services.relationships.change(author.id, MemberCommand.Mute) }) {
            change { it.withSilenced(author.id, true) }
            say(UiText.Resource(R.string.feed_member_muted_message, listOf(author.pseudo)), Undo {
                change { it.withSilenced(author.id, false) }
                services.relationships.change(author.id, MemberCommand.Unmute)
            })
        }
    }

    private fun report(reason: ReportReason) {
        val post = state.value.reporting ?: return

        change { it.copy(reporting = null) }
        act({ services.publications.reportPost(post.id, reason) }) {
            change { it.withRemoved(post.id, true) }
            say(UiText.Resource(R.string.feed_report_succeeded_message))
        }
    }

    private fun block() {
        val post = state.value.blocking ?: return

        change { it.copy(blocking = null) }
        act({ services.relationships.change(post.author.id, MemberCommand.Block) }) {
            change { it.withSilenced(post.author.id, true) }
            say(UiText.Resource(R.string.feed_member_blocked_message, listOf(post.author.pseudo)))
        }
    }

    /** Runs [call], then [done] when the server agreed, else says it failed. */
    private fun act(call: suspend () -> ApiResult<*>, done: suspend () -> Unit) {
        scope.launch {
            when (call()) {
                is ApiResult.Success -> done()
                is ApiResult.Error -> say(UiText.Resource(R.string.feed_action_failed_message))
            }
        }
    }

    private fun noticed(id: String, result: NrNoticeResult) {
        if (deletions.resolve(id, result == NrNoticeResult.Performed)) return

        change { current -> current.copy(notices = current.notices.filterNot { it.id == id }) }

        val undo = undos.remove(id) ?: return

        if (result == NrNoticeResult.Performed) scope.launch { undo.restore() }
    }

    /** A notice, with [label] running [undo] when there is one; without, a failure the member can do nothing about. */
    fun say(message: UiText, undo: Undo? = null, label: UiText = UiText.Resource(R.string.common_undo)) {
        notices++

        val id = "feed-$notices"

        undo?.let { undos[id] = it }
        change { it.copy(notices = it.notices + NrNotice(id, message, label.takeIf { undo != null })) }
    }
}

private fun FeedUiState.withRemoved(id: Long, removed: Boolean) =
    copy(removed = if (removed) this.removed + id else this.removed - id)

private fun FeedUiState.withSilenced(author: Long, silenced: Boolean) =
    copy(silenced = if (silenced) this.silenced + author else this.silenced - author)
