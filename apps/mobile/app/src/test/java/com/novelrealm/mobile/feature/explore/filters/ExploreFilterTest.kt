package com.novelrealm.mobile.feature.explore.filters

import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.data.catalog.NovelFilter
import com.novelrealm.mobile.core.designsystem.settingsitem.FilterChoice
import org.junit.Assert.assertEquals
import org.junit.Test

private const val FANTASY = 3L
private const val HORROR = 4L

class ExploreFilterTest {
    @Test
    fun aGenreCyclesFromIgnoredToIncludedToExcludedAndBack() {
        val ignored = ExploreFilters()
        val included = ignored.choose(FANTASY, ignored.choice(FANTASY).next())
        val excluded = included.choose(FANTASY, included.choice(FANTASY).next())
        val cleared = excluded.choose(FANTASY, excluded.choice(FANTASY).next())

        assertEquals(FilterChoice.Include, included.choice(FANTASY))
        assertEquals(ExploreFilters(excluded = setOf(FANTASY)), excluded)
        assertEquals(ignored, cleared)
    }

    @Test
    fun choosingOneGenreKeepsTheOthers() {
        val filters = ExploreFilters(included = setOf(FANTASY), excluded = setOf(HORROR))

        assertEquals(ExploreFilters(included = setOf(FANTASY, HORROR)), filters.choose(HORROR, FilterChoice.Include))
        assertEquals(ExploreFilters(excluded = setOf(HORROR)), filters.choose(FANTASY, FilterChoice.Any))
    }

    @Test
    fun pickingTheCurrentSortTurnsItAroundAndAnotherKeepsTheDirection() {
        val popular = ExploreSorting()

        assertEquals(ExploreSorting(ExploreSort.POPULARITY, ascending = true), popular.pick(ExploreSort.POPULARITY))
        assertEquals(ExploreSorting(ExploreSort.TITLE, ascending = false), popular.pick(ExploreSort.TITLE))
        assertEquals(ExploreSorting(ExploreSort.TITLE, ascending = true),
            popular.pick(ExploreSort.POPULARITY).pick(ExploreSort.TITLE))
    }

    @Test
    fun theBadgeCountsTheGenresAndTheStatusOfTheAppliedFiltersOnly() {
        val filters = ExploreFilters(setOf(FANTASY), setOf(HORROR), ExploreStatus.COMPLETED,
            ExploreSorting(ExploreSort.TITLE))

        assertEquals(3, ExploreFilter(listing = ExploreListing.FILTERED, filters = filters).activeFilters)
        assertEquals(0, ExploreFilter(listing = ExploreListing.FILTERED, filters = ExploreFilters(
            sorting = ExploreSorting(ExploreSort.TITLE))).activeFilters)
        assertEquals(0, ExploreFilter(listing = ExploreListing.POPULAR, filters = filters).activeFilters)
    }

    @Test
    fun thePresetsAskTheirOrderInItsNaturalDirection() {
        assertEquals(NovelFilter(query = "dune", sort = "popularity"), ExploreFilter(" dune ").toRequest())
        assertEquals(NovelFilter(query = "", sort = "recent"),
            ExploreFilter(listing = ExploreListing.LATEST).toRequest())
    }

    @Test
    fun theFilteredListingSendsEveryFilterAndTheDirection() {
        val filters = ExploreFilters(setOf(FANTASY), setOf(HORROR), ExploreStatus.ONGOING,
            ExploreSorting(ExploreSort.RATING, ascending = true))

        assertEquals(NovelFilter(query = "dune", genres = setOf(FANTASY), excludedGenres = setOf(HORROR),
            status = NovelStatus.ONGOING, sort = "rating", ascending = true),
            ExploreFilter("dune", ExploreListing.FILTERED, filters).toRequest())
    }

    @Test
    fun filtersLeftOverFromAnotherListingAreNotSent() {
        val stale = ExploreFilters(included = setOf(FANTASY), status = ExploreStatus.COMPLETED)

        assertEquals(NovelFilter(query = "", sort = "recent"),
            ExploreFilter(listing = ExploreListing.LATEST, filters = stale).toRequest())
    }
}
