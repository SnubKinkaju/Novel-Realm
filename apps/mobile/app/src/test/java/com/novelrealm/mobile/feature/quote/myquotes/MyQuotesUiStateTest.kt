package com.novelrealm.mobile.feature.quote.myquotes

import com.novelrealm.client.model.NovelQuoteCountResponse
import com.novelrealm.mobile.core.data.passage.QuoteFilter
import com.novelrealm.mobile.feature.quote.filter.QuoteFilters
import com.novelrealm.mobile.feature.quote.filter.QuotePeriod
import com.novelrealm.mobile.feature.quote.filter.QuoteSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val NOVEL_ID = 4L
private const val LAST_MONTH_DAYS = 30
private val DUNE = NovelQuoteCountResponse(count = 3, novelId = NOVEL_ID, novelTitle = "Dune")

class MyQuotesUiStateTest {

    @Test
    fun summarySpellsOutEveryActiveCriterion() {
        val state = MyQuotesUiState(
            counts = listOf(DUNE),
            filters = QuoteFilters(novelId = NOVEL_ID, sort = QuoteSort.Oldest, period = QuotePeriod.Week),
        )

        assertEquals("Dune · Plus anciennes d'abord · 7 derniers jours", state.filterSummary)
        assertEquals(3, state.filters.activeCount)
    }

    @Test
    fun searchFiltersTheListWithoutCountingAsACriterionOfThePanel() {
        val untouched = MyQuotesUiState()
        val searched = MyQuotesUiState(search = "pluie")

        assertNull(untouched.filterSummary)
        assertFalse(untouched.isFiltered)
        assertTrue(searched.isFiltered)
        assertEquals(0, searched.filters.activeCount)
    }

    @Test
    fun criteriaAndSearchBecomeTheFiltersOfTheServer() {
        val state = MyQuotesUiState(
            filters = QuoteFilters(novelId = NOVEL_ID, sort = QuoteSort.Oldest, period = QuotePeriod.Month),
            search = "pluie",
        )

        assertEquals(
            QuoteFilter(NOVEL_ID, "pluie", QuoteFilter.SORT_OLDEST, LAST_MONTH_DAYS),
            state.toFilter(),
        )
    }

    @Test
    fun deletingTheLastQuoteNeverMakesTheTotalNegative() {
        val state = MyQuotesUiState(total = 0)

        assertEquals(0L, state.withoutQuote(quoteId = 1).total)
    }
}
