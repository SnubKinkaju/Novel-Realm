package com.novelrealm.mobile.feature.novel.filter

import com.novelrealm.client.model.ChapterSort
import com.novelrealm.mobile.core.ui.novel.displayTitle
import com.novelrealm.mobile.feature.novel.chapters.ChapterRowUiState

enum class ReadFilter(val label: String) {
    ALL("Tous"),
    UNREAD("Non lus"),
    STARTED("En cours"),
    READ("Lus"),
}

enum class ChapterSwipeMode(val label: String) {
    STANDARD("Droite : lecture, gauche : signet"),
    REVERSED("Droite : signet, gauche : lecture"),
    DISABLED("Désactivés");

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

    fun matches(row: ChapterRowUiState): Boolean =
        matchesQuery(row) && matchesRead(row) && (!bookmarkedOnly || row.bookmarked)

    private fun matchesQuery(row: ChapterRowUiState): Boolean {
        val needle = query.trim()

        return needle.isEmpty() ||
            row.chapter.chapterNumber.toString().contains(needle) ||
            row.chapter.displayTitle.contains(needle, ignoreCase = true)
    }

    private fun matchesRead(row: ChapterRowUiState): Boolean = when (read) {
        ReadFilter.ALL -> true
        ReadFilter.UNREAD -> !row.read
        ReadFilter.STARTED -> row.startedPercent != null
        ReadFilter.READ -> row.read
    }
}
