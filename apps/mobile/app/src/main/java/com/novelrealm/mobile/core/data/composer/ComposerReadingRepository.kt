package com.novelrealm.mobile.core.data.composer

import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.passage.QuoteFilter
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.reading.HistoryRepository

/** What the composer reads of the member's reading: their quotes, their history, and the chapters of a novel. */
class ComposerReadingRepository(
    private val quotes: QuoteRepository,
    private val history: HistoryRepository,
    private val chapters: ChapterRepository,
) {
    suspend fun recentReadings() = history.getHistory(0)

    suspend fun orderedChapters(novelId: Long) = chapters.orderedChapters(novelId)

    /** The member's quotes, of [novelId] when it is not null, first page. */
    suspend fun quotes(novelId: Long?) = quotes.list(QuoteFilter(novelId = novelId), 0)
}
