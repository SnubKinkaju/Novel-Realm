package com.novelrealm.mobile.core.data.link

import kotlin.time.Instant
import com.novelrealm.mobile.core.database.Chapter_link as ChapterLinkRow
import com.novelrealm.mobile.core.database.Novel_link as NovelLinkRow

/** The server's rating, its number of votes and its number of readers of a novel, and when they were fetched. */
data class NovelFigures(val rating: Double?, val ratingCount: Long?, val readerCount: Long?, val at: Instant)

/**
 * What the server calls a local novel: its novel and its edition, the newest of its chapters the server told of, and
 * its figures. Only the link lane writes it, never the sync, and no library query reads it.
 */
data class NovelLink(
    val novelId: Long,
    val serverNovelId: Long?,
    val serverEditionId: Long?,
    val knownChapterId: Long?,
    val figures: NovelFigures?,
)

/** The work and the edition the server keeps a novel under. */
data class ServerIds(val novelId: Long, val editionId: Long)

/** What the server calls a local chapter, and the number it gives it. */
data class ChapterLink(val chapterId: Long, val serverChapterId: Long, val serverNumber: Long?)

internal fun NovelLinkRow.toNovelLink(): NovelLink = NovelLink(
    novelId = novel_id,
    serverNovelId = server_novel_id,
    serverEditionId = server_edition_id,
    knownChapterId = server_known_chapter_id,
    figures = server_figures_at?.let { NovelFigures(server_rating, server_rating_count, server_reader_count, it) },
)

internal fun ChapterLinkRow.toChapterLink(): ChapterLink = ChapterLink(chapter_id, server_chapter_id, server_number)
