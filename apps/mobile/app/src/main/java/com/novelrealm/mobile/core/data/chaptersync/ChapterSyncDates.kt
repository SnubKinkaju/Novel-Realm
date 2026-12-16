package com.novelrealm.mobile.core.data.chaptersync

import com.novelrealm.mobile.core.data.novel.Novel
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * The fetch dates of the chapters one list of a novel adds, from one [flowStart], so that a newer chapter always sorts
 * after an older one whatever page brought it. The first complete list of a novel, its [seed], is its back catalogue:
 * its chapters are dated before the novel joined the library, so that none counts as news.
 */
class ChapterSyncDates(val flowStart: Instant, val seed: Boolean, favoriteAt: Instant?) {

    private val newest = if (seed) minOf(favoriteAt ?: flowStart, flowStart) - 1.milliseconds else flowStart

    /** The fetch date of the chapter at [index] of the list, the newest first. */
    fun dateFetch(index: Int): Instant = newest - index.milliseconds

    companion object {
        /** The dates of a list of [novel], whose list is a seed while no complete list was ever stored. */
        fun of(novel: Novel, flowStart: Instant): ChapterSyncDates =
            ChapterSyncDates(flowStart, novel.chapterListCompleteAt == null, novel.favoriteAt)
    }
}
