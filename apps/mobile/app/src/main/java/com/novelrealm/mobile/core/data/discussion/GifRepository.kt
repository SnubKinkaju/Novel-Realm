package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.api.GifApi
import com.novelrealm.client.model.GifPageResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The GIF search, through the server's proxy of the provider: the app never talks to the provider and holds no key.
 * A cursor is the opaque position of the next page, as the previous page returned it.
 */
class GifRepository(private val gifApi: GifApi) {

    private val availability = Mutex()
    private var cachedAvailability: Boolean? = null

    /**
     * Whether the server offers GIFs. Its answer is kept for the life of the process, the server's configuration not
     * changing meanwhile. A failed call answers false without being kept: the button hides rather than leading to an
     * error, and the next composer asks again.
     */
    suspend fun isAvailable(): Boolean = availability.withLock {
        cachedAvailability?.let { return@withLock it }

        when (val result = safeApiCall { gifApi.availability() }) {
            is ApiResult.Success -> result.data.available.also { cachedAvailability = it }
            is ApiResult.Error -> false
        }
    }

    suspend fun search(query: String, cursor: String?): ApiResult<GifPageResponse> =
        safeApiCall { gifApi.search(q = query, pos = cursor) }

    /** The trending GIFs, which the picker shows before anything is typed. */
    suspend fun featured(cursor: String?): ApiResult<GifPageResponse> = safeApiCall { gifApi.featured(pos = cursor) }
}
