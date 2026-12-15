package com.novelrealm.mobile.core.data.source.archiveofourown

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.feature.explore.sourcefilter.sortAscending
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun FilterList.search(query: String = ""): List<Pair<String, String?>> {
    val url = "https://archiveofourown.org/works/search".toHttpUrl().newBuilder().addSearch(query, this).build()

    return url.parameters()
}

private fun HttpUrl.parameters(): List<Pair<String, String?>> =
    (0 until querySize).map { queryParameterName(it) to queryParameterValue(it) }

private inline fun <reified T : Filter<*>> FilterList.one(): T = filterIsInstance<T>().single()

class ArchiveOfOurOwnFiltersTest {

    @Test
    fun eachFilterIsSentAsTheParameterOfTheSearchOfTheSite() {
        val filters = archiveOfOurOwnFilters()
        val fields = filters.filterIsInstance<SearchField>().associateBy { it.name }

        filters.one<SortFilter>().state = Filter.Sort.Selection(index = 2, ascending = true)
        filters.one<RatingFilter>().state = 3
        filters.one<CompletionFilter>().state = 2
        filters.one<CrossoverFilter>().state = Filter.TriState.STATE_EXCLUDE
        filters.one<SingleChapterFilter>().state = true
        filters.one<WarningsFilter>().state.take(2).forEach { it.state = true }
        filters.one<CategoriesFilter>().state.first().state = true
        fields.getValue(FilterLabel.FANDOMS.key).state = " Fandom A , Fandom B "
        fields.getValue(FilterLabel.EXCLUDED_TAGS.key).state = "Angst"
        fields.getValue(FilterLabel.WORD_RANGE.key).state = "<5000"

        assertEquals(
            listOf(
                "work_search[query]" to "coffee shop",
                "work_search[rating_ids]" to "11",
                "work_search[complete]" to "T",
                "work_search[crossover]" to "F",
                "work_search[single_chapter]" to "1",
                "work_search[archive_warning_ids][]" to "14",
                "work_search[archive_warning_ids][]" to "16",
                "work_search[category_ids][]" to "116",
                "work_search[fandom_names]" to "Fandom A,Fandom B",
                "work_search[excluded_tag_names]" to "Angst",
                "work_search[word_count]" to "<5000",
                "work_search[sort_column]" to "hits",
                "work_search[sort_direction]" to "asc",
            ),
            filters.search(" coffee shop "),
        )
    }

    @Test
    fun filtersLeftAsTheyAreSendOnlyTheOrderTheMostKudosFirst() {
        assertEquals(
            listOf("work_search[sort_column]" to "kudos_count", "work_search[sort_direction]" to "desc"),
            archiveOfOurOwnFilters().search(),
        )
    }

    // The filter sheet turns a tap into the next order from the state of the filter, as Mihon's does.
    @Test
    fun theFirstOrderAMemberTapsComesDescending() {
        val filters = archiveOfOurOwnFilters()
        val sort = filters.one<SortFilter>()
        val kudos = sort.values.indexOf(FilterLabel.KUDOS.key)

        sort.state = Filter.Sort.Selection(kudos, sortAscending(sort.state, kudos))

        assertEquals(
            listOf("work_search[sort_column]" to "kudos_count", "work_search[sort_direction]" to "desc"),
            filters.search(),
        )
    }

    @Test
    fun wordsTypedWithTheOrderLeftAsItIsComeByRelevance() {
        assertEquals(
            listOf(
                "work_search[query]" to "tea",
                "work_search[sort_column]" to "_score",
                "work_search[sort_direction]" to "desc",
            ),
            archiveOfOurOwnFilters().search("tea"),
        )
    }

    @Test
    fun onlyTheCrossoversWhenTheirFilterIsIncluded() {
        val filters = archiveOfOurOwnFilters()

        filters.one<CrossoverFilter>().state = Filter.TriState.STATE_INCLUDE

        assertTrue("work_search[crossover]" to "T" in filters.search())
    }

    @Test
    fun theLabelsOfTheFiltersAreThoseTheAppTranslates() {
        val filters = archiveOfOurOwnFilters()
        val labels = filters.map { it.name } + filters.one<SortFilter>().values +
            filters.one<RatingFilter>().values + filters.one<WarningsFilter>().state.map { it.name }
        val untranslated = labels.filter { it.isNotEmpty() && FilterLabel.of(it) == null }

        assertEquals(emptyList<String>(), untranslated)
    }
}
