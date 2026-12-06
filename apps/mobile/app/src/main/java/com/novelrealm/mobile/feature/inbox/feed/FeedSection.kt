package com.novelrealm.mobile.feature.inbox.feed

import com.novelrealm.mobile.core.ui.date.LocalDay
import com.novelrealm.mobile.core.ui.date.calendarDay

private const val WEEK_DAYS = 7L

/** The coarse sections of a list whose rows each carry their own time, as Instagram and Bluesky divide theirs. */
internal enum class FeedSection(val label: String) {
    Today("Aujourd'hui"),
    Week("Cette semaine"),
    Earlier("Plus tôt"),
}

/** A date the device places ahead of today, its clock behind the server's, still reads as today. */
internal fun feedSection(iso: String?, day: LocalDay): FeedSection {
    val date = calendarDay(iso, day.zone) ?: return FeedSection.Earlier

    return when {
        !date.isBefore(day.date) -> FeedSection.Today
        date.isAfter(day.date.minusDays(WEEK_DAYS)) -> FeedSection.Week
        else -> FeedSection.Earlier
    }
}

/**
 * The rows of each section, the sections in their order: a row the server moved up, a group of reactions grown since
 * an earlier day, joins its section rather than opening a second « Plus tôt » above « Aujourd'hui ».
 */
internal fun <T> feedSections(items: List<T>, dateOf: (T) -> String?, day: LocalDay): Map<FeedSection, List<T>> =
    items.groupBy { feedSection(dateOf(it), day) }.toSortedMap()
