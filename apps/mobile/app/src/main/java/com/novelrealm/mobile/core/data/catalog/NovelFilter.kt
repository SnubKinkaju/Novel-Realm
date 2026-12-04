package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.model.NovelStatus

/**
 * What the catalogue is narrowed to: a null filter is left out of the request, and so is a blank [query], which
 * searches the title and the author. [sort] is `recent`, the server's default, `title`, `popularity` or `rating`.
 */
data class NovelFilter(
    val query: String? = null,
    val genreId: Long? = null,
    val status: NovelStatus? = null,
    val sort: String? = null,
)
