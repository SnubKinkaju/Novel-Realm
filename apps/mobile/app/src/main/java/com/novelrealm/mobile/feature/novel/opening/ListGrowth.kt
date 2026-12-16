package com.novelrealm.mobile.feature.novel.opening

import com.novelrealm.mobile.core.data.chapter.Chapter

/**
 * How the list waits while the site lists a novel's chapters. Mihon waits for the end, which suits a manga's list,
 * given in one request; a novel's runs to thousands of chapters over tens of the site's pages, so that a list that
 * waits stays empty for up to a minute. A first listing therefore grows, and only a refresh of a list already drawn
 * waits as Mihon's does.
 */
sealed interface ListingHold {

    /** Every row is drawn as soon as it is written. */
    data object None : ListingHold

    /** A refresh of a list already drawn: only the chapters of [ids] are drawn until the end, as on Mihon's page. */
    data class Whole(val ids: Set<Long>) : ListingHold

    /**
     * A first listing: the first rows show at once, then the rows that come after those drawn in the page's order
     * join them, so that nothing above what the member reads moves; the others wait for the end.
     */
    data object Growing : ListingHold
}

/** The rows a page draws under a [ListingHold], which remembers the rows it drew last. */
internal class ListGrowth {
    private var drawn: Set<Long> = emptySet()

    /** The rows of [rows] to draw now, [ordered] giving them in the page's order once filtered. */
    fun shown(hold: ListingHold, rows: List<Chapter>, ordered: (List<Chapter>) -> List<Chapter>): List<Chapter> {
        val kept = when (hold) {
            ListingHold.None -> rows
            is ListingHold.Whole -> rows.filter { it.id in hold.ids }
            ListingHold.Growing -> grown(rows, ordered)
        }

        drawn = kept.mapTo(HashSet()) { it.id }

        return kept
    }

    private fun grown(rows: List<Chapter>, ordered: (List<Chapter>) -> List<Chapter>): List<Chapter> {
        if (drawn.isEmpty()) return rows

        val order = ordered(rows)
        val last = order.indexOfLast { it.id in drawn }
        val joining = order.subList(last + 1, order.size).mapTo(HashSet()) { it.id }

        return rows.filter { it.id in drawn || it.id in joining }
    }
}
