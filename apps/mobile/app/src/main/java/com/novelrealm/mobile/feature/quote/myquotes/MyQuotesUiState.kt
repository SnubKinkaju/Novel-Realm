package com.novelrealm.mobile.feature.quote.myquotes

import com.novelrealm.client.model.NovelQuoteCountResponse
import com.novelrealm.client.model.PageResponseQuoteResponse
import com.novelrealm.client.model.QuoteAnchorResponse
import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.mobile.core.data.passage.QuoteFilter
import com.novelrealm.mobile.core.data.passage.isLastPage
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.feature.quote.filter.QuoteFilters
import com.novelrealm.mobile.feature.quote.filter.QuotePeriod
import com.novelrealm.mobile.feature.quote.filter.QuoteSort

private const val SUMMARY_SEPARATOR = " · "

internal const val FIRST_PAGE = 0

internal const val DEAD_PASSAGE_MESSAGE = "Ce passage n'existe plus dans le chapitre — la citation, elle, reste ici."

data class PassageTarget(
    val novelId: Long,
    val chapterId: Long,
    val blockIndex: Int,
)

/** [navigateTo] is the passage the screen opens once, then hands back with [MyQuotesAction.NavigationHandled]. */
data class MyQuotesUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val quotes: List<QuoteResponse> = emptyList(),
    val counts: List<NovelQuoteCountResponse> = emptyList(),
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

    val selectedNovel: NovelQuoteCountResponse? get() = counts.firstOrNull { it.novelId == filters.novelId }

    /** Spelled out under the total: a filter left on and forgotten makes the collection look empty or incomplete. */
    val filterSummary: String?
        get() = buildList {
            selectedNovel?.let { add(it.novelTitle) }

            if (filters.sort != QuoteSort.Recent) add(filters.sort.label)

            if (filters.period != QuotePeriod.All) add(filters.period.label)
        }.takeIf { it.isNotEmpty() }?.joinToString(SUMMARY_SEPARATOR)

    fun toFilter(): QuoteFilter =
        QuoteFilter(
            novelId = filters.novelId,
            query = search,
            sort = filters.sort.apiValue,
            days = filters.period.days,
        )

    fun withFirstPage(page: PageResponseQuoteResponse): MyQuotesUiState =
        copy(
            isLoading = false,
            quotes = page.content,
            total = page.totalElements,
            endReached = page.isLastPage,
            nextPage = FIRST_PAGE + 1,
        )

    fun withNextPage(page: PageResponseQuoteResponse): MyQuotesUiState =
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
    fun withAnchor(result: ApiResult<QuoteAnchorResponse>): MyQuotesUiState = when (result) {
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
