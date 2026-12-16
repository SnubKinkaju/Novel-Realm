package com.novelrealm.mobile.core.data.link

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The server ids of local novels and chapters, which the link lane fills in the background so that the community
 * screens can reach them. These writes touch only the link tables: no screen of the library or the reader re-reads.
 */
class LinkRepository(private val handler: DatabaseHandler) {

    suspend fun getNovelLink(novelId: Long): NovelLink? = handler.await {
        novel_linkQueries.getLink(novelId).awaitAsOneOrNull()?.toNovelLink()
    }

    /** The link of [novelId] as it changes, for the figures of the novel screen: no other query reads the table. */
    fun subscribeNovelLink(novelId: Long): Flow<NovelLink?> =
        handler.subscribeToOneOrNull { novel_linkQueries.getLink(novelId) }
            .map { it?.toNovelLink() }
            .distinctUntilChanged()

    suspend fun getNovelLinkByServerEdition(serverEditionId: Long): NovelLink? = handler.await {
        novel_linkQueries.getLinkByServerEdition(serverEditionId).awaitAsOneOrNull()?.toNovelLink()
    }

    suspend fun setNovelIds(novelId: Long, serverNovelId: Long?, serverEditionId: Long?) = handler.write {
        database.novel_linkQueries.upsertIds(novelId, serverNovelId, serverEditionId)
    }

    /** Records that the server told of [serverChapterId]: the newest known only grows. */
    suspend fun advanceKnownChapter(novelId: Long, serverChapterId: Long) = handler.write {
        database.novel_linkQueries.advanceKnownChapter(serverChapterId, novelId)
    }

    suspend fun setFigures(novelId: Long, figures: NovelFigures) = handler.write {
        database.novel_linkQueries.setFigures(
            rating = figures.rating,
            ratingCount = figures.ratingCount,
            readerCount = figures.readerCount,
            figuresAt = figures.at,
            novelId = novelId,
        )
    }

    /**
     * What the server's lookup found of a novel: its ids when it knows them, and its figures, in one transaction. A
     * novel the server does not know keeps the ids it had, if any.
     */
    suspend fun saveLookup(novelId: Long, ids: ServerIds?, figures: NovelFigures) = handler.write {
        val links = database.novel_linkQueries
        val known = links.getLink(novelId).awaitAsOneOrNull()

        when {
            ids != null -> links.upsertIds(novelId, ids.novelId, ids.editionId)
            known == null -> links.upsertIds(novelId, null, null)
        }

        links.setFigures(figures.rating, figures.ratingCount, figures.readerCount, figures.at, novelId)
    }

    /**
     * What a report of a novel's sheet taught: its ids, the server's id of each chapter it named, and the newest of
     * them, written in one transaction so that the community surfaces see a novel linked whole or not at all.
     */
    suspend fun saveReport(novelId: Long, ids: ServerIds, chapters: List<ChapterLink>) = handler.write {
        val links = database.novel_linkQueries

        links.upsertIds(novelId, ids.novelId, ids.editionId)
        chapters.forEach { database.chapter_linkQueries.upsert(it.chapterId, it.serverChapterId, it.serverNumber) }
        chapters.maxOfOrNull { it.serverChapterId }?.let { links.advanceKnownChapter(it, novelId) }
    }

    /** The server merged [absorbed] into [kept]: the novels linked to the first are linked to the second. */
    suspend fun remapServerNovel(absorbed: Long, kept: Long) = handler.write {
        database.novel_linkQueries.remapServerNovel(kept, absorbed)
    }

    suspend fun getChapterLinks(novelId: Long): List<ChapterLink> = handler.await {
        chapter_linkQueries.getLinksByNovelId(novelId).awaitAsList().map { it.toChapterLink() }
    }

    suspend fun setChapterLinks(links: List<ChapterLink>) = handler.write {
        links.forEach { database.chapter_linkQueries.upsert(it.chapterId, it.serverChapterId, it.serverNumber) }
    }
}
