package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.api.GifApi
import com.novelrealm.client.model.GifAvailabilityResponse
import com.novelrealm.client.model.GifPageResponse

/**
 * A [GifApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty.
 */
class FakeGifApi : GifApi {

    var onAvailability: suspend () -> GifAvailabilityResponse = { GifAvailabilityResponse(available = false) }
    var onSearch: suspend (query: String, cursor: String?) -> GifPageResponse = { _, _ -> gifPage(emptyList()) }
    var onFeatured: suspend (cursor: String?) -> GifPageResponse = { gifPage(emptyList()) }

    override suspend fun availability(): GifAvailabilityResponse = onAvailability()

    override suspend fun search(q: String, limit: Int?, pos: String?): GifPageResponse = onSearch(q, pos)

    override suspend fun featured(limit: Int?, pos: String?): GifPageResponse = onFeatured(pos)
}
