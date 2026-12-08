package com.novelrealm.mobile.core.data.composer

import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.passage.QuoteFilter
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.core.network.dataOrNull

/** What the composer reads of the member's reading: their quotes, their history, and the chapters of a novel. */
class ComposerReadingRepository(
    private val quotes: QuoteRepository,
    private val history: HistoryRepository,
    private val chapters: ChapterRepository,
) {
    suspend fun recentReadings() = history.getHistory(0)

    /** The chapters of a novel in reading order, or null when the list cannot be had. */
    suspend fun orderedChapters(novelId: Long) = chapters.getChapters(novelId).dataOrNull()

    /** The member's quotes, of [novelId] when it is not null, first page. */
    suspend fun quotes(novelId: Long?) = quotes.list(QuoteFilter(novelId = novelId), 0)
}
