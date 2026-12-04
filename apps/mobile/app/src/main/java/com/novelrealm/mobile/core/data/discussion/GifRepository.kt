package com.novelrealm.mobile.data.repository.discussion

import com.novelrealm.mobile.data.remote.api.discussion.GifApi
import com.novelrealm.mobile.data.remote.dto.discussion.GifPageDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class GifRepository(private val gifApi: GifApi) {

    private var cachedAvailability: Boolean? = null

    /**
     * Whether the server offers GIFs. Its answer is kept for the life of the process, the server's configuration not
     * changing meanwhile. A failed call answers false without being kept: the button hides rather than leading to an
     * error, and the next composer asks again.
     */
    suspend fun isAvailable(): Boolean {
        cachedAvailability?.let { return it }

        return when (val result = safeApiCall { gifApi.availability() }) {
            is ApiResult.Success -> result.data.available.also { cachedAvailability = it }
            is ApiResult.Error -> false
        }
    }

    suspend fun search(query: String, cursor: String?): ApiResult<GifPageDto> =
        safeApiCall { gifApi.search(query = query, cursor = cursor) }

    suspend fun featured(cursor: String?): ApiResult<GifPageDto> =
        safeApiCall { gifApi.featured(cursor = cursor) }
}
