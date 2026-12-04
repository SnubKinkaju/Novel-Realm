package com.novelrealm.mobile.data.remote.api.discussion

import com.novelrealm.mobile.data.remote.dto.discussion.GifAvailabilityDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifPageDto

/**
 * A [GifApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeGifApi : GifApi {

    var onAvailability: suspend () -> GifAvailabilityDto = { GifAvailabilityDto() }
    var onSearch: suspend (query: String, cursor: String?) -> GifPageDto = { _, _ -> GifPageDto() }
    var onFeatured: suspend (cursor: String?) -> GifPageDto = { GifPageDto() }

    override suspend fun availability(): GifAvailabilityDto = onAvailability()

    override suspend fun search(query: String, limit: Int, cursor: String?): GifPageDto = onSearch(query, cursor)

    override suspend fun featured(limit: Int, cursor: String?): GifPageDto = onFeatured(cursor)
}
