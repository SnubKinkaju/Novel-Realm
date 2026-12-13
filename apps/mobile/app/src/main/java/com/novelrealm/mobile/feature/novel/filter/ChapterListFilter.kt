package com.novelrealm.mobile.feature.novel.filter

import java.util.Locale
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.ChapterSort
import com.novelrealm.mobile.feature.novel.chapters.ChapterRowUiState
import androidx.annotation.StringRes
import com.novelrealm.mobile.R

enum class ReadFilter(@param:StringRes val label: Int) {
    ALL(R.string.novel_chapter_filter_all_label),
    UNREAD(R.string.novel_chapter_filter_unread_label),
    STARTED(R.string.novel_chapter_filter_started_label),
    READ(R.string.novel_chapter_filter_read_label),
}

enum class ChapterSwipeMode(@param:StringRes val label: Int) {
    STANDARD(R.string.novel_chapter_swipe_standard_label),
    REVERSED(R.string.novel_chapter_swipe_reversed_label),
    DISABLED(R.string.novel_chapter_swipe_disabled_label);

    companion object {
        internal fun stored(value: String?): ChapterSwipeMode = entries.firstOrNull { it.name == value } ?: STANDARD
    }
}

/** Commands such as marking previous chapters read use the full chapter order even when the list is filtered. */
data class ChapterListFilter(
    val query: String = "",
    val sortBy: ChapterSort = ChapterSort.NUMBER,
    val numberOnly: Boolean = false,
    val read: ReadFilter = ReadFilter.ALL,
    val bookmarkedOnly: Boolean = false,
) {
    val isActive: Boolean get() = query.isNotBlank() || read != ReadFilter.ALL || bookmarkedOnly

    fun matches(row: ChapterRowUiState, titlePattern: String = "%s"): Boolean =
        matchesQuery(row, titlePattern) && matchesRead(row) && (!bookmarkedOnly || row.bookmarked)

    private fun matchesQuery(row: ChapterRowUiState, titlePattern: String): Boolean {
        val needle = query.trim()

        return needle.isEmpty() ||
            row.chapter.chapterNumber.toString().contains(needle) ||
            row.chapter.searchTitle(titlePattern).contains(needle, ignoreCase = true)
    }

    private fun matchesRead(row: ChapterRowUiState): Boolean = when (read) {
        ReadFilter.ALL -> true
        ReadFilter.UNREAD -> !row.read
        ReadFilter.STARTED -> row.startedPercent != null
        ReadFilter.READ -> row.read
    }
}

internal fun ChapterResponse.searchTitle(pattern: String): String =
    title.ifBlank { String.format(Locale.ROOT, pattern, chapterNumber.toString()) }
