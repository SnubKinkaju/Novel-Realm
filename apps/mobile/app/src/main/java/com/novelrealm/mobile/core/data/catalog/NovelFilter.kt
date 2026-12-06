package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.model.NovelStatus

/**
 * What the catalogue is narrowed to: an empty or null filter is left out of the request, and so is a blank [query],
 * which searches the title and the author. A novel has every one of [genres] and none of [excludedGenres]. [sort] is
 * `recent`, the server's default, `title`, `popularity` or `rating`; a null [ascending] keeps its natural direction.
 */
data class NovelFilter(
    val query: String? = null,
    val genres: Set<Long> = emptySet(),
    val excludedGenres: Set<Long> = emptySet(),
    val status: NovelStatus? = null,
    val sort: String? = null,
    val ascending: Boolean? = null,
)
