package com.novelrealm.mobile.core.data.outbox

import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.PostDraft
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.network.ApiResult

/** Where a post of the outbox stands: waiting for its turn, on its way, or failed until the member acts on it. */
sealed interface OutboxPhase {
    data object Queued : OutboxPhase

    /** [progress], from 0 to 1, counts the bytes of the images sent; null while there is nothing to count. */
    data class Sending(val progress: Float? = null) : OutboxPhase

    data class Failed(val reason: PostFailure) : OutboxPhase
}

/** A post the outbox holds until the server has it, known by the key of its draft. */
data class OutboxPost(val draft: PostDraft, val phase: OutboxPhase) {
    val key: String get() = draft.key
}

/**
 * Where a post goes: the images to the composer's server, the post to the publications, and first the card of a
 * quote, given to the server if it lacks it, whose failure never stops the post.
 */
class OutboxServers(
    val composer: ComposerRepository,
    val publications: SocialPublicationRepository,
    val cards: suspend (Long) -> Unit = {},
)

sealed interface PostFailure {
    data class Request(val error: ApiResult.Error) : PostFailure
    data object Interrupted : PostFailure
}
