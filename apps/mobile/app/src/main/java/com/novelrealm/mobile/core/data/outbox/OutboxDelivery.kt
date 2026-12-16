package com.novelrealm.mobile.core.data.outbox

import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.data.communitypick.LinkedBook
import com.novelrealm.mobile.core.data.composer.PostDraft
import com.novelrealm.mobile.core.network.ApiResult
import java.io.File

/**
 * What the sending of one post tells the outbox, for the account and the session that started it: the post then
 * changes in that account's queue only, and no request leaves once that session ended.
 */
internal interface OutboxTrack {
    /** True while the session that sent the post goes on: no request of it goes under another account. */
    fun holds(): Boolean

    fun phase(phase: OutboxPhase)

    /** The post now knows the server's id of one more image, which a retry or a restart does not upload again. */
    fun uploaded(draft: PostDraft)

    fun published(post: SocialPostResponse)
}

/**
 * Sends one post: its images first, each kept once, then the card of its quote, then the server's ids of its book,
 * and the post under the key of its draft.
 */
internal class OutboxDelivery(
    private val draft: PostDraft,
    private val servers: OutboxServers,
    private val track: OutboxTrack,
) {
    private var shown: Float? = null

    suspend fun run() {
        val uploaded = upload()?.takeIf { track.holds() } ?: return

        uploaded.card?.let { servers.steps.cards(it.quoteId) }

        val book = uploaded.book?.takeIf { uploaded.card == null && it.localNovelId > 0 }
        val link = book?.let { servers.steps.links(it.localNovelId, it.veilingChapterId) }

        if (book != null && link == null) return track.phase(OutboxPhase.Failed(PostFailure.Unlinked))

        if (track.holds()) publish(uploaded, link)
    }

    private suspend fun publish(post: PostDraft, link: LinkedBook?) {
        when (val result = servers.publications.publishPost(post.key, post.request(link))) {
            is ApiResult.Error -> track.phase(OutboxPhase.Failed(PostFailure.Request(result)))
            is ApiResult.Success -> track.published(result.data)
        }
    }

    /** The post with every image on the server, or null once an upload failed or the session ended. */
    private suspend fun upload(): PostDraft? {
        var current = draft
        val waiting = draft.images.filter { it.mediaId == null }
        val total = waiting.sumOf { File(it.path).length() }.coerceAtLeast(1)
        var done = 0L

        if (waiting.isNotEmpty()) progress(0f)

        for ((index, image) in draft.images.withIndex()) {
            if (image.mediaId != null) continue

            val upload = if (track.holds()) {
                servers.composer.upload(image) { sent -> progress((done + sent).toFloat() / total) }
            } else null

            if (upload !is ApiResult.Success) {
                if (upload is ApiResult.Error) track.phase(OutboxPhase.Failed(PostFailure.Request(upload)))

                return null
            }

            done += File(image.path).length()
            current = current.copy(images = current.images.toMutableList().apply {
                set(index, image.copy(mediaId = upload.data.id))
            })

            track.uploaded(current)
        }

        return current
    }

    /** Moves the bar by whole percents only, so that a fast network does not redraw the Fil for every chunk. */
    private fun progress(fraction: Float) {
        val percent = (fraction.coerceIn(0f, 1f) * PERCENT).toInt() / PERCENT

        if (shown != percent) {
            shown = percent
            track.phase(OutboxPhase.Sending(percent))
        }
    }
}

private const val PERCENT = 100f
