package com.novelrealm.mobile.feature.quote.myquotes

import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.mobile.feature.quote.filter.QuoteFilters

sealed interface MyQuotesAction {

    data object Back : MyQuotesAction

    data object Retry : MyQuotesAction

    data object LoadMore : MyQuotesAction

    data class Search(val query: String) : MyQuotesAction

    data class ChangeFilters(val filters: QuoteFilters) : MyQuotesAction

    /** Drops the search along with the criteria of the panel. */
    data object ClearAll : MyQuotesAction

    data class Delete(val quote: QuoteResponse) : MyQuotesAction

    /** Asks where the quoted block stands today: the chapter may have been rewritten since. */
    data class OpenPassage(val quote: QuoteResponse) : MyQuotesAction

    data object NavigationHandled : MyQuotesAction

    data object ActionErrorShown : MyQuotesAction
}
