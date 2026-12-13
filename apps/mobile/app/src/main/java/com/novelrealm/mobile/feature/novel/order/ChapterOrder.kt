package com.novelrealm.mobile.feature.novel.order

import com.novelrealm.mobile.feature.novel.filter.searchTitle
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.ChapterSort
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.core.ui.date.parseInstant
import com.novelrealm.mobile.feature.novel.chapters.ChapterRowUiState
import com.novelrealm.mobile.feature.novel.filter.ChapterListFilter

/**
 * What the order of the chapter list depends on: two equal keys give the same list. The progress and the bookmarks
 * are null while the filter does not read them, so that marking a chapter keeps the order of an unfiltered list.
 */
data class ChapterOrderKey(
    val chapters: List<ChapterResponse>,
    val filter: ChapterListFilter,
    val ascending: Boolean,
    val progress: Map<Long, ChapterProgress>? = null,
    val bookmarks: Set<Long>? = null,
    val chapterTitlePattern: String = "%s",
)

/** The chapters of the list in its order, with the key they were ordered for. */
data class ChapterListing(val key: ChapterOrderKey? = null, val chapters: List<ChapterResponse> = emptyList())

/** The chapters the filter keeps, in the order of their numbers. */
fun ChapterOrderKey.shown(): List<ChapterResponse> = if (filter.isActive) {
    chapters.filter { chapter ->
        filter.matches(ChapterRowUiState(chapter, progress?.get(chapter.id), bookmarks.orEmpty().contains(chapter.id),
            selected = false), chapterTitlePattern)
    }
} else {
    chapters
}

fun ChapterOrderKey.ordered(): List<ChapterResponse> {
    val shown = shown()
    val sorted = when (filter.sortBy) {
        ChapterSort.NUMBER, ChapterSort.UNKNOWN_DEFAULT_OPEN_API -> shown
        ChapterSort.TITLE -> shown.sortedByKey { it.searchTitle(chapterTitlePattern).lowercase() }
        ChapterSort.ADDED_AT -> shown.sortedByKey { addedAtKey(it.createdAt) }
    }

    return if (ascending) sorted else sorted.asReversed()
}

fun ChapterOrderKey.listing(): ChapterListing = ChapterListing(this, ordered())

/**
 * A text that orders as the instant: the UTC form the API writes, its fraction padded to nine digits. Parsing each of
 * 3 144 dates took about 12 ms of the main thread on the sort switch; only another form, such as an offset, is parsed.
 */
internal fun addedAtKey(iso: String?): String? {
    val utc = iso?.takeIf { it.length >= UTC_MIN_LENGTH && it[DATE_TIME_SEPARATOR] == 'T' && it.endsWith('Z') }
        ?: parseInstant(iso)?.toString()
        ?: return null
    val dot = utc.indexOf('.')

    return if (dot < 0) utc.dropLast(1) + NO_FRACTION else utc.substring(0, dot) +
        utc.substring(dot + 1, utc.length - 1).padEnd(NO_FRACTION.length, '0')
}

private const val UTC_MIN_LENGTH = 20
private const val DATE_TIME_SEPARATOR = 10
private const val NO_FRACTION = "000000000"

/** Computes each key once: `sortedBy` computes two per comparison, which parsed some 75 000 dates per sort. */
private fun <K : Comparable<K>> List<ChapterResponse>.sortedByKey(key: (ChapterResponse) -> K?): List<ChapterResponse> =
    map { it to key(it) }.sortedWith(compareBy(nullsFirst<K>()) { it.second }).map { it.first }
