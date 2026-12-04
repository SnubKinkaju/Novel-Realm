package com.novelrealm.mobile.data.remote.dto.passage

/**
 * The filters of the quote collection, sent as query parameters. A null [novelId] keeps every novel, and a null or
 * blank [query], searched in the quoted text, is left out. [sort] is [SORT_RECENT] or [SORT_OLDEST], and [days] keeps
 * the quotes of the last days, [ALL_TIME] keeping them all.
 */
data class QuoteFiltersDto(
    val novelId: Long? = null,
    val query: String? = null,
    val sort: String = SORT_RECENT,
    val days: Int = ALL_TIME,
) {

    fun toQueryMap(): Map<String, String> = buildMap {
        novelId?.let { put(NOVEL_PARAMETER, it.toString()) }
        query?.takeIf { it.isNotBlank() }?.let { put(QUERY_PARAMETER, it) }
        put(SORT_PARAMETER, sort)
        put(DAYS_PARAMETER, days.toString())
    }

    companion object {
        const val SORT_RECENT = "recent"
        const val SORT_OLDEST = "oldest"
        const val ALL_TIME = 0

        private const val NOVEL_PARAMETER = "novelId"
        private const val QUERY_PARAMETER = "q"
        private const val SORT_PARAMETER = "sort"
        private const val DAYS_PARAMETER = "days"
    }
}
