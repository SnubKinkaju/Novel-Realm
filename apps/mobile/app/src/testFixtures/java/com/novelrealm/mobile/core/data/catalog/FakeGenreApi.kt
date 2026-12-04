package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.GenreApi
import com.novelrealm.client.model.GenreResponse

/** A [GenreApi] that answers through [onFindAll], which a test replaces; it answers no genre by default. */
class FakeGenreApi : GenreApi {

    var onFindAll: suspend () -> List<GenreResponse> = { emptyList() }

    override suspend fun findAll(): List<GenreResponse> = onFindAll()
}
