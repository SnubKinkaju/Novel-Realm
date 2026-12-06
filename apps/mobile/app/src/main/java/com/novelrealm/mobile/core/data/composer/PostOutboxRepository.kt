package com.novelrealm.mobile.core.data.composer

import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.network.ApiResult
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where the one post being sent stands. */
sealed interface OutboxState {
    data object Idle : OutboxState
    /** [progress], from 0 to 1, counts the bytes of the images sent; null while there is nothing to count. */
    data class Sending(val draft: PostDraft, val progress: Float? = null) : OutboxState
    data class Failed(val draft: PostDraft, val message: String) : OutboxState
    data class Sent(val post: SocialPostResponse) : OutboxState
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

/**
 * Sends a post after the composer closed, in the scope of the application: the images first, each kept once, then the
 * post under the key of its draft. The draft stays on the device until the server has the post, so a failure, a
 * retry or a restart never loses it nor posts it twice. [drafts] is the slot of the outbox, not the composer's.
 */
class PostOutboxRepository(
    private val scope: CoroutineScope,
    private val drafts: PostDraftStore,
    private val servers: OutboxServers,
) {
    private val composer = servers.composer
    private val publications = servers.publications

    private val state = MutableStateFlow<OutboxState>(
        drafts.load()?.let { OutboxState.Failed(it, INTERRUPTED) } ?: OutboxState.Idle,
    )

    val status: StateFlow<OutboxState> = state.asStateFlow()

    /** Sends [draft]; a failed post still waiting is given up for it. */
    fun send(draft: PostDraft) {
        if (state.value is OutboxState.Sending) return

        val dropped = (state.value as? OutboxState.Failed)?.draft

        if (dropped != null && dropped.key != draft.key) drafts.discard(dropped)

        drafts.save(draft)
        state.value = OutboxState.Sending(draft)
        scope.launch { deliver(draft) }
    }

    fun retry() {
        (state.value as? OutboxState.Failed)?.let { send(it.draft) }
    }

    /** The member gives up the failed post: its draft and images go. */
    fun abandon() {
        (state.value as? OutboxState.Failed)?.let { drafts.discard(it.draft) }
        acknowledge()
    }

    /** Hands the failed post back to the composer, to be changed and sent again under the same key. */
    fun reclaim(): PostDraft? {
        val failed = (state.value as? OutboxState.Failed)?.draft ?: return null

        drafts.discard(failed, keepImages = true)
        state.value = OutboxState.Idle

        return failed
    }

    /** The feed has shown the result: the outbox waits for the next post. */
    fun acknowledge() {
        if (state.value !is OutboxState.Sending) state.value = OutboxState.Idle
    }

    private suspend fun deliver(draft: PostDraft) {
        var current = draft
        val waiting = draft.images.filter { it.mediaId == null }
        val total = waiting.sumOf { File(it.path).length() }.coerceAtLeast(1)
        var done = 0L

        if (waiting.isNotEmpty()) state.value = OutboxState.Sending(draft, 0f)

        for ((index, image) in draft.images.withIndex()) {
            if (image.mediaId != null) continue

            val upload = composer.upload(image) { sent -> progress(draft, (done + sent).toFloat() / total) }

            when (upload) {
                is ApiResult.Error -> return fail(current, upload)
                is ApiResult.Success -> {
                    done += File(image.path).length()

                    val kept = image.copy(mediaId = upload.data.id)
                    current = current.copy(images = current.images.toMutableList().apply { set(index, kept) })
                    drafts.save(current)
                }
            }
        }

        current.card?.let { servers.cards(it.quoteId) }

        when (val result = publications.publishPost(current.key, current.request())) {
            is ApiResult.Error -> fail(current, result)
            is ApiResult.Success -> {
                drafts.discard(current)
                state.value = OutboxState.Sent(result.data)
            }
        }
    }

    /** Moves the bar by whole percents only, so that a fast network does not redraw the Fil for every chunk. */
    private fun progress(draft: PostDraft, fraction: Float) {
        val percent = (fraction.coerceIn(0f, 1f) * PERCENT).toInt() / PERCENT
        val shown = (state.value as? OutboxState.Sending)?.progress

        if (shown != percent) state.value = OutboxState.Sending(draft, percent)
    }

    private fun fail(draft: PostDraft, error: ApiResult.Error) {
        state.value = OutboxState.Failed(draft, publishMessage(error.code))
    }
}

/** The words of a refused publication; a missing code is a lost connection. */
fun publishMessage(code: Int?): String = when (code) {
    null -> "Publication impossible : vérifiez votre connexion."
    HTTP_CONFLICT -> "Cette citation est déjà publiée."
    HTTP_TOO_MANY -> "Limite de publications atteinte pour aujourd’hui."
    HTTP_FORBIDDEN -> "Publication refusée."
    else -> "Publication impossible."
}

private const val PERCENT = 100f
private const val INTERRUPTED = "Publication interrompue."
private const val HTTP_FORBIDDEN = 403
private const val HTTP_CONFLICT = 409
private const val HTTP_TOO_MANY = 429
