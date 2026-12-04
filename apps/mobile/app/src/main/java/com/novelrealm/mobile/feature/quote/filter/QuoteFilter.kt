package com.novelrealm.mobile.feature.quote.filter

import com.novelrealm.mobile.core.data.passage.QuoteFilter

private const val DAYS_IN_WEEK = 7
private const val DAYS_IN_MONTH = 30
private const val DAYS_IN_YEAR = 365

enum class QuoteSort(val apiValue: String, val label: String) {
    Recent(QuoteFilter.SORT_RECENT, "Plus récentes d'abord"),
    Oldest(QuoteFilter.SORT_OLDEST, "Plus anciennes d'abord"),
}

/**
 * Rolling days rather than calendar months: "this month" means nothing on the first of the month and would depend on
 * the time zone of the device, where a number of days is computed the same everywhere.
 */
enum class QuotePeriod(val days: Int, val label: String) {
    All(QuoteFilter.ALL_TIME, "Depuis toujours"),
    Week(DAYS_IN_WEEK, "7 derniers jours"),
    Month(DAYS_IN_MONTH, "30 derniers jours"),
    Year(DAYS_IN_YEAR, "12 derniers mois"),
}

/** The criteria of the filter panel. The search is not one of them: it has its own field, always visible. */
data class QuoteFilters(
    val novelId: Long? = null,
    val sort: QuoteSort = QuoteSort.Recent,
    val period: QuotePeriod = QuotePeriod.All,
) {

    val activeCount: Int
        get() = listOf(novelId != null, sort != QuoteSort.Recent, period != QuotePeriod.All).count { it }
}
