package com.novelrealm.mobile.data.remote.dto.catalog

/**
 * The filters of the catalogue, sent as query parameters: a null filter is left out, and so is a blank [query], which
 * searches the title and the author. [sort] is `recent`, the server's default, `title` or `popularity`.
 */
data class NovelFiltersDto(
    val query: String? = null,
    val genreId: Long? = null,
    val status: String? = null,
    val sort: String? = null,
) {

    fun toQueryMap(): Map<String, String> = buildMap {
        query?.takeIf { it.isNotBlank() }?.let { put(QUERY_PARAMETER, it) }
        genreId?.let { put(GENRE_PARAMETER, it.toString()) }
        status?.let { put(STATUS_PARAMETER, it) }
        sort?.let { put(SORT_PARAMETER, it) }
    }

    private companion object {
        const val QUERY_PARAMETER = "q"
        const val GENRE_PARAMETER = "genreId"
        const val STATUS_PARAMETER = "status"
        const val SORT_PARAMETER = "sort"
    }
}
