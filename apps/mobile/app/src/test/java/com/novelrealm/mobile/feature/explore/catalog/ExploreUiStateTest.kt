package com.novelrealm.mobile.ui.explore.editorial

import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import org.junit.Assert.assertEquals
import org.junit.Test

class ExploreShowcaseTest {

    @Test
    fun theMostFollowedNovelsAreFeaturedFirstAndTheRecentOnesCompleteThem() {
        val showcase = ExploreShowcase.of(recent = novels(10, 1), popular = novels(1, 2))

        assertEquals(novels(1, 2, 10), showcase.featured)
    }

    @Test
    fun theCarouselHoldsFiveNovels() {
        val showcase = ExploreShowcase.of(recent = novels(6, 7), popular = novels(1, 2, 3, 4, 5))

        assertEquals(novels(1, 2, 3, 4, 5), showcase.featured)
        assertEquals(novels(6, 7), showcase.recent)
    }

    @Test
    fun aFeaturedNovelLeavesTheRows() {
        val showcase = ExploreShowcase.of(recent = novels(1, 2, 3, 4, 5, 6), popular = novels(5, 6, 7, 8, 9, 10))

        assertEquals(novels(5, 6, 7, 8, 9), showcase.featured)
        assertEquals(novels(1, 2, 3, 4), showcase.recent)
        assertEquals(novels(10), showcase.popular)
    }

    @Test
    fun aNovelSentTwiceShowsOnce() {
        val showcase = ExploreShowcase.of(recent = emptyList(), popular = novels(1, 1, 2))

        assertEquals(novels(1, 2), showcase.featured)
    }

    private fun novels(vararg ids: Long) = ids.map { NovelDto(id = it, title = "Roman $it") }
}
