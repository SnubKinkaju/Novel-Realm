package com.novelrealm.mobile.ui.explore.editorial

import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto

private const val FEATURED_COUNT = 5

/** The editorial entry of the tab, loaded once whatever the filters: the featured carousel and two rows. */
data class ExploreShowcase(
    val featured: List<NovelDto> = emptyList(),
    val recent: List<NovelDto> = emptyList(),
    val popular: List<NovelDto> = emptyList(),
) {

    companion object {

        /**
         * The most followed novels are featured first, completed by the most recent when they are few. A featured
         * novel leaves the rows below, where it would show twice.
         */
        fun of(recent: List<NovelDto>, popular: List<NovelDto>): ExploreShowcase {
            val distinctRecent = recent.distinctBy { it.id }
            val distinctPopular = popular.distinctBy { it.id }
            val featured = (distinctPopular + distinctRecent).distinctBy { it.id }.take(FEATURED_COUNT)
            val featuredIds = featured.map { it.id }.toSet()

            return ExploreShowcase(
                featured = featured,
                recent = distinctRecent.filter { it.id !in featuredIds },
                popular = distinctPopular.filter { it.id !in featuredIds },
            )
        }
    }
}

data class NovelCardActions(
    val onNovelClick: (Long) -> Unit,
    val onToggleLibrary: (Long) -> Unit,
)
