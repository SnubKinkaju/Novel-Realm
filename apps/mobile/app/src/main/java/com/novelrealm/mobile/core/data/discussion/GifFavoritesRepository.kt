package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.api.GifFavoriteApi
import com.novelrealm.client.model.GifFavoriteImportRequest
import com.novelrealm.client.model.GifFavoriteRequest
import com.novelrealm.client.model.GifFavoriteResponse
import com.novelrealm.client.model.GifResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import java.net.HttpURLConnection.HTTP_CLIENT_TIMEOUT
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The favourites a member keeps at most, the API's `GifFavoriteService.MAX_FAVORITES`. */
internal const val MAX_GIF_FAVORITES = 200

private const val HTTP_TOO_MANY_REQUESTS = 429

/**
 * The favourite GIFs of the signed-in member, kept by the server and cached on the device by account ([account] names
 * the signed-in one, null while signed out).
 *
 * A toggle shows at once and is sent in the background. Without a network it waits in the queue of the store and
 * leaves with the next [sync]; the server refusing it for good undoes it, and its error is returned for a notice. The
 * last toggle of a GIF wins. The first [sync] of an account sends the favourites the device kept on its own, once;
 * from then on the device follows the server.
 */
class GifFavoritesRepository(
    private val api: GifFavoriteApi,
    private val store: GifFavoritesStore,
    private val account: () -> String?,
) {
    private val sending = Mutex()

    /** The accounts whose favourites came from the server since the process started. */
    private val synced = mutableSetOf<String>()

    /** The favourites of the signed-in member, the most recent first; reading them switches the cache to them. */
    fun favorites(): StateFlow<List<GifResponse>> {
        store.select(account())

        return store.favorites
    }

    /** Success also when the change waits for the network; an error once the server refused it and it was undone. */
    suspend fun toggle(gif: GifResponse): ApiResult<Unit> {
        val member = account()
        val change = member?.let { store.select(it); store.toggle(it, gif) }

        if (member == null || change == null) return ApiResult.Success(Unit)

        return sending.withLock { settle(member, change) }
    }

    /** Sends the device's own favourites once, then the queued changes, then takes the server's list. */
    suspend fun sync(): ApiResult<Unit> = sending.withLock {
        val member = account() ?: return@withLock ApiResult.Success(Unit)

        store.select(member)

        val server = when (val result = safeApiCall { api.list() }) {
            is ApiResult.Success -> result.data
            is ApiResult.Error -> return@withLock result
        }

        importDeviceFavorites(member, server)?.let { return@withLock it }
        flush(member)?.let { return@withLock it }

        when (val result = safeApiCall { api.list() }) {
            is ApiResult.Success -> {
                synced += member
                ApiResult.Success(store.replace(member, result.data.map { it.toGif() }))
            }

            is ApiResult.Error -> result
        }
    }

    /**
     * [sync] unless it already succeeded for the signed-in member since the process started: a list of messages shows
     * its hearts right without asking the server each time it opens. The picker still syncs each time.
     */
    suspend fun syncOnce(): ApiResult<Unit> {
        val member = account()

        if (member == null || sending.withLock { member in synced }) return ApiResult.Success(Unit)

        return sync()
    }

    // The favourites the server already has keep their place; the others fill the room left under the cap. A refusal
    // is final, and they are not offered again.
    private suspend fun importDeviceFavorites(member: String, server: List<GifFavoriteResponse>): ApiResult.Error? {
        val held = server.mapTo(HashSet()) { it.id }
        val missing = store.deviceFavorites(member).filterNot { it.id in held }
            .take((MAX_GIF_FAVORITES - server.size).coerceAtLeast(0))

        if (missing.isNotEmpty()) {
            val result = safeApiCall { api.importAll(GifFavoriteImportRequest(missing.map { it.toRequest() })) }

            if (result is ApiResult.Error && result.waits) return result
        }

        store.imported(member)

        return null
    }

    // A change the server refuses is dropped: the list of the server, taken next, shows what it kept.
    private suspend fun flush(member: String): ApiResult.Error? {
        for (change in store.pending(member)) {
            val result = send(change)

            if (result is ApiResult.Error && result.waits) return result

            store.delivered(member, change)
        }

        return null
    }

    private suspend fun settle(member: String, change: GifFavoriteChange): ApiResult<Unit> =
        when (val result = send(change)) {
            is ApiResult.Success -> result.also { store.delivered(member, change) }
            is ApiResult.Error -> if (result.waits) ApiResult.Success(Unit) else result.also {
                store.rollBack(member, change)
            }
        }

    private suspend fun send(change: GifFavoriteChange): ApiResult<Unit> {
        val gif = change.gif

        return if (change.favorite) {
            safeApiCall { api.add(gif.id, gif.toGif().toRequest()) }.withoutData()
        } else {
            safeApiCall { api.remove(gif.id) }
        }
    }
}

/** No answer, a session to renew, or a server that may answer later: the change is sent again, not undone. */
private val ApiResult.Error.waits: Boolean
    get() = code == null || code == HTTP_UNAUTHORIZED || code == HTTP_CLIENT_TIMEOUT ||
        code == HTTP_TOO_MANY_REQUESTS || code >= HTTP_INTERNAL_ERROR

private fun ApiResult<GifFavoriteResponse>.withoutData(): ApiResult<Unit> = when (this) {
    is ApiResult.Success -> ApiResult.Success(Unit)
    is ApiResult.Error -> this
}

private fun GifResponse.toRequest(): GifFavoriteRequest =
    GifFavoriteRequest(height = height, id = id, previewUrl = previewUrl, url = url, width = width)

private fun GifFavoriteResponse.toGif(): GifResponse =
    GifResponse(height = height, id = id, previewUrl = previewUrl, url = url, width = width)
