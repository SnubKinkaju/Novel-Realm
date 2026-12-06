package com.novelrealm.mobile.core.data.composer

import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.session.SessionScoped
import com.novelrealm.mobile.core.network.ApiResult
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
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
 *
 * A post belongs to the account that sent it: when the session ends, its delivery stops and its draft waits in that
 * account's slot, and [signedIn] reloads the outbox for whoever signs in next, so no account sees or sends another's.
 */
class PostOutboxRepository(
    private val scope: CoroutineScope,
    private val drafts: PostDraftStore,
    private val servers: OutboxServers,
    signedIn: Flow<Boolean> = emptyFlow(),
) : SessionScoped {
    private val composer = servers.composer
    private val publications = servers.publications
    private val lock = Any()

    private var owner: String? = drafts.owner()

    /** Changes with each sign-out and each change of account, which a delivery started before stops at. */
    private var session = 0
    private var delivery: Job? = null

    private val state = MutableStateFlow(restored(owner))

    val status: StateFlow<OutboxState> = state.asStateFlow()

    init {
        scope.launch { signedIn.collect { follow() } }
    }

    /** Sends [draft]; a failed post still waiting is given up for it. */
    fun send(draft: PostDraft) {
        synchronized(lock) {
            follow()

            if (state.value is OutboxState.Sending) return

            val dropped = (state.value as? OutboxState.Failed)?.draft
            val sending = Delivery(draft, owner)

            if (dropped != null && dropped.key != draft.key) drafts.discard(dropped, owner)

            drafts.save(draft, owner)
            state.value = OutboxState.Sending(draft)
            delivery = scope.launch { sending.run() }
        }
    }

    fun retry() {
        synchronized(lock) {
            follow()
            (state.value as? OutboxState.Failed)?.let { send(it.draft) }
        }
    }

    /** The member gives up the failed post: its draft and images go. */
    fun abandon() {
        synchronized(lock) {
            follow()
            (state.value as? OutboxState.Failed)?.let { drafts.discard(it.draft, owner) }
            acknowledge()
        }
    }

    /** Hands the failed post back to the composer, to be changed and sent again under the same key. */
    fun reclaim(): PostDraft? = synchronized(lock) {
        follow()

        val failed = (state.value as? OutboxState.Failed)?.draft ?: return null

        drafts.discard(failed, owner, keepImages = true)
        state.value = OutboxState.Idle

        failed
    }

    /** The feed has shown the result: the outbox waits for the next post. */
    fun acknowledge() {
        synchronized(lock) { if (state.value !is OutboxState.Sending) state.value = OutboxState.Idle }
    }

    /** The post being sent stops where it is, kept with what it already uploaded in its account's slot. */
    override fun onSessionEnded() {
        synchronized(lock) { switchTo(null) }
    }

    /**
     * Shows the post of the account signed in now, if another account held the outbox. The account is read under the
     * lock: a sign-out clears it before calling [onSessionEnded], which then comes after any switch to the old one.
     */
    private fun follow() {
        synchronized(lock) {
            val account = drafts.owner()

            if (account != owner) switchTo(account)
        }
    }

    private fun switchTo(account: String?) {
        delivery?.cancel()
        delivery = null
        session++
        owner = account
        state.value = restored(account)
    }

    private fun restored(account: String?): OutboxState =
        drafts.load(account)?.let { OutboxState.Failed(it, INTERRUPTED) } ?: OutboxState.Idle

    /**
     * The sending of one post, for the account and the session that started it: it writes the post's progress to that
     * account's slot only, and stops before the next request once that session ended.
     */
    private inner class Delivery(private val draft: PostDraft, private val account: String?) {
        private val started = session

        suspend fun run() {
            var current = draft
            val waiting = draft.images.filter { it.mediaId == null }
            val total = waiting.sumOf { File(it.path).length() }.coerceAtLeast(1)
            var done = 0L

            if (waiting.isNotEmpty()) show(OutboxState.Sending(draft, 0f))

            for ((index, image) in draft.images.withIndex()) {
                if (image.mediaId != null) continue

                if (!holds()) return

                val upload = composer.upload(image) { sent -> progress((done + sent).toFloat() / total) }

                when (upload) {
                    is ApiResult.Error -> return show(OutboxState.Failed(current, publishMessage(upload.code)))
                    is ApiResult.Success -> {
                        done += File(image.path).length()

                        val kept = image.copy(mediaId = upload.data.id)
                        current = current.copy(images = current.images.toMutableList().apply { set(index, kept) })
                        drafts.save(current, account)
                    }
                }
            }

            publish(current)
        }

        private suspend fun publish(post: PostDraft) {
            if (!holds()) return

            post.card?.let { servers.cards(it.quoteId) }

            if (!holds()) return

            when (val result = publications.publishPost(post.key, post.request())) {
                is ApiResult.Error -> show(OutboxState.Failed(post, publishMessage(result.code)))
                is ApiResult.Success -> {
                    drafts.discard(post, account)
                    show(OutboxState.Sent(result.data))
                }
            }
        }

        /** True while the session that sent the post goes on: no request of it goes under another account. */
        private fun holds(): Boolean = synchronized(lock) { started == session }

        private fun show(value: OutboxState) {
            synchronized(lock) { if (started == session) state.value = value }
        }

        /** Moves the bar by whole percents only, so that a fast network does not redraw the Fil for every chunk. */
        private fun progress(fraction: Float) {
            val percent = (fraction.coerceIn(0f, 1f) * PERCENT).toInt() / PERCENT
            val shown = (state.value as? OutboxState.Sending)?.progress

            if (shown != percent) show(OutboxState.Sending(draft, percent))
        }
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
