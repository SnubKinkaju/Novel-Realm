package com.novelrealm.mobile.core.data.outbox

import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.PostDraft
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository

/** Where a post of the outbox stands: waiting for its turn, on its way, or failed until the member acts on it. */
sealed interface OutboxPhase {
    data object Queued : OutboxPhase

    /** [progress], from 0 to 1, counts the bytes of the images sent; null while there is nothing to count. */
    data class Sending(val progress: Float? = null) : OutboxPhase

    data class Failed(val message: String) : OutboxPhase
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

/** The words of a refused publication; a missing code is a lost connection. */
fun publishMessage(code: Int?): String = when (code) {
    null -> "Publication impossible : vérifiez votre connexion."
    HTTP_CONFLICT -> "Cette citation est déjà publiée."
    HTTP_TOO_MANY -> "Limite de publications atteinte pour aujourd’hui."
    HTTP_FORBIDDEN -> "Publication refusée."
    else -> "Publication impossible."
}

private const val HTTP_FORBIDDEN = 403
private const val HTTP_CONFLICT = 409
private const val HTTP_TOO_MANY = 429
