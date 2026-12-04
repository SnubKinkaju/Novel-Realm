package com.novelrealm.mobile.ui.quotes

import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.dto.passage.NovelQuoteCountDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteAnchorDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteFiltersDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage

private const val DAYS_IN_WEEK = 7
private const val DAYS_IN_MONTH = 30
private const val DAYS_IN_YEAR = 365
private const val SUMMARY_SEPARATOR = " · "

internal const val FIRST_PAGE = 0

internal const val DEAD_PASSAGE_MESSAGE = "Ce passage n'existe plus dans le chapitre — la citation, elle, reste ici."

enum class QuoteSort(val apiValue: String, val label: String) {
    Recent(QuoteFiltersDto.SORT_RECENT, "Plus récentes d'abord"),
    Oldest(QuoteFiltersDto.SORT_OLDEST, "Plus anciennes d'abord"),
}

/**
 * Rolling days rather than calendar months: "this month" means nothing on the first of the month and would depend on
 * the time zone of the device, where a number of days is computed the same everywhere.
 */
enum class QuotePeriod(val days: Int, val label: String) {
    All(QuoteFiltersDto.ALL_TIME, "Depuis toujours"),
    Week(DAYS_IN_WEEK, "7 derniers jours"),
    Month(DAYS_IN_MONTH, "30 derniers jours"),
    Year(DAYS_IN_YEAR, "12 derniers mois"),
}

data class PassageTarget(
    val novelId: Long,
    val chapterId: Long,
    val blockIndex: Int,
)

/** The criteria of the filter panel. The search is not one of them: it has its own field, always visible. */
data class QuoteFilters(
    val novelId: Long? = null,
    val sort: QuoteSort = QuoteSort.Recent,
    val period: QuotePeriod = QuotePeriod.All,
) {

    val activeCount: Int
        get() = listOf(novelId != null, sort != QuoteSort.Recent, period != QuotePeriod.All).count { it }
}

/** [navigateTo] is the passage the screen opens once, then hands back with `navigationHandled`. */
data class MyQuotesUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val quotes: List<QuoteDto> = emptyList(),
    val counts: List<NovelQuoteCountDto> = emptyList(),
    val filters: QuoteFilters = QuoteFilters(),
    val search: String = "",
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val nextPage: Int = FIRST_PAGE,
    val total: Long = 0,
    val actionError: String? = null,
    val navigateTo: PassageTarget? = null,
) {

    /** Whether an empty list may come from the criteria rather than from an empty collection. */
    val isFiltered: Boolean get() = filters.activeCount > 0 || search.isNotBlank()

    val selectedNovel: NovelQuoteCountDto? get() = counts.firstOrNull { it.novelId == filters.novelId }

    /** Spelled out under the total: a filter left on and forgotten makes the collection look empty or incomplete. */
    val filterSummary: String?
        get() = buildList {
            selectedNovel?.let { add(it.novelTitle) }

            if (filters.sort != QuoteSort.Recent) add(filters.sort.label)

            if (filters.period != QuotePeriod.All) add(filters.period.label)
        }.takeIf { it.isNotEmpty() }?.joinToString(SUMMARY_SEPARATOR)

    fun toFiltersDto(): QuoteFiltersDto =
        QuoteFiltersDto(
            novelId = filters.novelId,
            query = search,
            sort = filters.sort.apiValue,
            days = filters.period.days,
        )

    fun withFirstPage(page: PageDto<QuoteDto>): MyQuotesUiState =
        copy(
            isLoading = false,
            quotes = page.content,
            total = page.totalElements,
            endReached = page.isLastPage,
            nextPage = FIRST_PAGE + 1,
        )

    fun withNextPage(page: PageDto<QuoteDto>): MyQuotesUiState =
        copy(
            isLoadingMore = false,
            quotes = (quotes + page.content).distinctBy { it.id },
            endReached = page.isLastPage,
            nextPage = nextPage + 1,
        )

    fun withoutQuote(quoteId: Long): MyQuotesUiState =
        copy(
            quotes = quotes.filterNot { it.id == quoteId },
            total = (total - 1).coerceAtLeast(0),
        )

    /** A passage whose block left the chapter is reported rather than opened anywhere in the reader. */
    fun withAnchor(result: ApiResult<QuoteAnchorDto>): MyQuotesUiState = when (result) {
        is ApiResult.Error -> copy(actionError = result.userMessage())
        is ApiResult.Success -> result.data.let { anchor ->
            if (anchor.alive) {
                copy(navigateTo = PassageTarget(anchor.novelId, anchor.chapterId, anchor.blockIndex))
            } else {
                copy(actionError = DEAD_PASSAGE_MESSAGE)
            }
        }
    }
}
