package com.novelrealm.mobile.core.data.chaptersync

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterListRepository
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.chapter.ServerChapterChange
import com.novelrealm.mobile.core.data.chapter.ServerChapterRow
import com.novelrealm.mobile.core.data.link.ChapterLink
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.database.write.NovelWriteLocks
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject

/**
 * A chapter of a novel as the server lists it: its [url] on the site, its [serverChapterId], its [ordinal] in the
 * server's order (the first chapter first) and the time the server first [reportedAt] it.
 */
data class ServerChapter(
    val url: String,
    val name: String,
    val number: Double?,
    val serverChapterId: Long,
    val ordinal: Long,
    val reportedAt: Instant,
    val publishedAt: Instant? = null,
)

/**
 * The chapters the server lists for a novel, the third way chapters reach the device beside a site's list and a pull.
 * A stored chapter only learns its server id: the site's list alone writes its name, order and removal, and a chapter
 * the site dropped stays dropped. A chapter the device lacks is added, provisional until a complete site list names
 * it, when the novel has no complete site list or the server found it after the last one; it is news then, and
 * announced, but the back catalogue of a novel never listed is dated before it joined the library.
 */
class InsertServerChapters(
    private val novelRepository: NovelRepository,
    private val chapterListRepository: ChapterListRepository,
    private val locks: NovelWriteLocks,
    private val clock: Clock = Clock.System,
) {

    /** Stores the server's [chapters] of [novelId] and returns those to announce as new. */
    suspend fun await(novelId: Long, chapters: List<ServerChapter>): List<Chapter> {
        if (chapters.isEmpty()) return emptyList()

        return locks.withLock(novelId) {
            val novel = novelRepository.getNovelById(novelId)
            val dates = ChapterSyncDates.of(novel, clock.now())
            val stored = chapterListRepository.getChaptersByUrls(novelId, chapters.map { it.url })
                .associateBy { it.url }
            val completeAt = novel.chapterListCompleteAt
            val missing = chapters.filter { it.url !in stored && (completeAt == null || it.reportedAt > completeAt) }
                .sortedByDescending { it.ordinal }
            val added = chapterListRepository.insertServerChapters(ServerChapterChange(
                novelId = novelId,
                added = missing.mapIndexed { index, chapter -> chapter.toRow(novelId, dates.dateFetch(index)) },
                links = chapters.mapNotNull { chapter -> stored[chapter.url]?.let { chapter.linkOf(it.id) } },
                knownChapterId = chapters.maxOf { it.serverChapterId },
            ))

            if (dates.seed) emptyList() else added
        }
    }

    private fun ServerChapter.linkOf(chapterId: Long) = ChapterLink(chapterId, serverChapterId, ordinal)

    private fun ServerChapter.toRow(novelId: Long, dateFetch: Instant) = ServerChapterRow(
        chapter = Chapter(
            id = -1,
            novelId = novelId,
            url = url,
            name = name,
            scanlator = null,
            chapterNumber = number ?: -1.0,
            dateUpload = publishedAt,
            // The site lists the newest first: a provisional row ranks by the server's order the same way
            sourceOrder = -ordinal,
            memo = EMPTY_MEMO,
            read = false,
            bookmark = false,
            finishedAt = null,
            dateFetch = dateFetch,
            blockCount = null,
            removedAt = null,
            provisional = true,
            position = ChapterPosition.START,
        ),
        serverChapterId = serverChapterId,
        serverNumber = ordinal,
    )

    private companion object {
        val EMPTY_MEMO = JsonObject(emptyMap())
    }
}
