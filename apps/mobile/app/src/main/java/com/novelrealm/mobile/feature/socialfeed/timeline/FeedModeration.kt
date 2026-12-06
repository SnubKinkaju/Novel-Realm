package com.novelrealm.mobile.feature.socialfeed.timeline

import com.novelrealm.client.model.ReportReason
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.data.composer.PostOutboxRepository
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.network.ApiResult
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
 * seconds: a deletion reaches the server only once that time is over, a hidden post or a silenced member comes back
 * with a second call.
 */
internal class FeedModeration(
    private val scope: CoroutineScope,
    private val services: FeedServices,
    private val state: StateFlow<FeedUiState>,
    private val change: ((FeedUiState) -> FeedUiState) -> Unit,
) {
    /** What « Annuler » does on a notice, and what its end without it commits. */
    class Undo(val restore: suspend () -> Unit, val commit: suspend () -> Unit = {})

    private val undos = mutableMapOf<String, Undo>()
    private var notices = 0

    /** « Impossible d'actualiser le fil » with « Réessayer », which runs [retry]. */
    fun offerRetry(retry: () -> Unit) = say("Impossible d’actualiser le fil", Undo({ retry() }), "Réessayer")

    fun onAction(action: FeedAction) {
        when (action) {
            is FeedAction.Delete -> delete(action.post)
            is FeedAction.Hide -> hide(action.post)
            is FeedAction.Mute -> mute(action.post)
            is FeedAction.Pin -> act({ services.members.pin(action.post.id) }) { say("Épinglée à votre profil") }
            is FeedAction.AskReport -> change { it.copy(reporting = action.post) }
            is FeedAction.Report -> report(action.reason)
            is FeedAction.AskBlock -> change { it.copy(blocking = action.post) }
            FeedAction.Block -> block()
            is FeedAction.Noticed -> noticed(action.id, action.result)
            else -> Unit
        }
    }

    private fun delete(post: SocialPostResponse) {
        change { it.withRemoved(post.id, true) }
        say("Publication supprimée", Undo({ change { it.withRemoved(post.id, false) } }) {
            when (services.publications.withdrawPost(post.id)) {
                is ApiResult.Success -> services.outbox.acknowledge()
                is ApiResult.Error -> {
                    change { it.withRemoved(post.id, false) }
                    say("Suppression impossible.")
                }
            }
        })
    }

    private fun hide(post: SocialPostResponse) = act({ services.publications.hidePost(post.id, true) }) {
        change { it.withRemoved(post.id, true) }
        say("Publication masquée", Undo({
            change { it.withRemoved(post.id, false) }
            services.publications.hidePost(post.id, false)
        }))
    }

    private fun mute(post: SocialPostResponse) {
        val author = post.author

        act({ services.relationships.change(author.id, MemberCommand.Mute) }) {
            change { it.withSilenced(author.id, true) }
            say("${author.pseudo} est en sourdine", Undo({
                change { it.withSilenced(author.id, false) }
                services.relationships.change(author.id, MemberCommand.Unmute)
            }))
        }
    }

    private fun report(reason: ReportReason) {
        val post = state.value.reporting ?: return

        change { it.copy(reporting = null) }
        act({ services.publications.reportPost(post.id, reason) }) {
            change { it.withRemoved(post.id, true) }
            say("Merci, la publication est signalée.")
        }
    }

    private fun block() {
        val post = state.value.blocking ?: return

        change { it.copy(blocking = null) }
        act({ services.relationships.change(post.author.id, MemberCommand.Block) }) {
            change { it.withSilenced(post.author.id, true) }
            say("${post.author.pseudo} est bloqué")
        }
    }

    /** Runs [call], then [done] when the server agreed, else says it failed. */
    private fun act(call: suspend () -> ApiResult<*>, done: suspend () -> Unit) {
        scope.launch {
            when (call()) {
                is ApiResult.Success -> done()
                is ApiResult.Error -> say("L’action a échoué. Réessayez.")
            }
        }
    }

    private fun noticed(id: String, result: NrNoticeResult) {
        change { current -> current.copy(notices = current.notices.filterNot { it.id == id }) }

        val undo = undos.remove(id) ?: return

        scope.launch { if (result == NrNoticeResult.Performed) undo.restore() else undo.commit() }
    }

    /** A notice, with [label] running [undo] when there is one; without, a failure the member can do nothing about. */
    fun say(message: String, undo: Undo? = null, label: String = "Annuler") {
        notices++

        val id = "feed-$notices"

        undo?.let { undos[id] = it }
        change { it.copy(notices = it.notices + NrNotice(id, message, label.takeIf { undo != null })) }
    }

    /** The tab goes away: the deletions still waiting for their « Annuler » go now, in the scope of the application. */
    fun flush() {
        val waiting = undos.values.toList()

        undos.clear()
        services.publications.finishLater { waiting.forEach { it.commit() } }
    }
}

private fun FeedUiState.withRemoved(id: Long, removed: Boolean) =
    copy(removed = if (removed) this.removed + id else this.removed - id)

private fun FeedUiState.withSilenced(author: Long, silenced: Boolean) =
    copy(silenced = if (silenced) this.silenced + author else this.silenced - author)
