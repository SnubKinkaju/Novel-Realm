package com.novelrealm.mobile.core.data.communitybook

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import com.novelrealm.client.model.ChapterRefResponse
import com.novelrealm.client.model.NovelRefResponse
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novellookup.toDomainNovel
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.sourcedb.SourceRepository
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import com.novelrealm.mobile.core.database.write.NovelWriteLocks
import com.novelrealm.mobile.core.database.write.WriteScope
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject

/**
 * The novels and chapters of the phone that the community's locators name: found by the server's ids the link lane
 * wrote, else by their natural key, else made from the locator itself, linked at once. A novel made this way is not
 * initialized, so that its page fetches the details and the chapters from its site; a chapter made this way is
 * provisional until the site's complete list names it.
 */
class CommunityBookRepository(
    private val handler: DatabaseHandler,
    private val locks: NovelWriteLocks,
    private val clock: Clock = Clock.System,
) {
    private val novels = NovelRepository(handler)
    private val sources = SourceRepository(handler)

    /** The novel of the phone linked to the server's edition [editionId]. */
    suspend fun novelOfEdition(editionId: Long): Long? = handler.await {
        novel_linkQueries.getLinkByServerEdition(editionId).awaitAsList().firstOrNull()?.novel_id
    }

    /** The phone's novel linked to the server's work [serverNovelId]: the edition the member keeps or read last. */
    suspend fun novelOfWork(serverNovelId: Long): Long? = handler.await {
        community_pickQueries.novelOfWork(serverNovelId).awaitAsOneOrNull()
    }

    /** The chapter of the phone linked to the server's chapter [serverChapterId]. */
    suspend fun chapterOfServer(serverChapterId: Long): Long? = handler.await {
        chapter_linkQueries.getLinkByServerId(serverChapterId).awaitAsList().firstOrNull()?.chapter_id
    }

    /**
     * The novel [ref] locates: the one stored at its address under the source of its site's family, given the ids of
     * the locator when it had none, or a new one made from the locator.
     */
    suspend fun novelOf(ref: NovelRefResponse): Long {
        val novelId = novelAt(SiteNovel(ref.source, ref.address, ref.title, ref.cover))

        handler.write {
            val link = database.novel_linkQueries.getLink(novelId).awaitAsOneOrNull()

            if (link?.server_edition_id == null) {
                database.novel_linkQueries.upsertIds(novelId, ref.novelId, ref.editionId)
            }
        }

        return novelId
    }

    /**
     * The novel stored at [novel]'s address under the source of its site's family, or a new one made from it, with no
     * server id. A site the phone does not know becomes a stub, whose novel opens in the state that offers a migration.
     */
    suspend fun novelAt(novel: SiteNovel): Long {
        val sourceId = sources.ensureSource(sources.getSourceByKey(novel.source)?.family ?: novel.source)
        val stored = novels.getNovelByUrlAndSourceId(novel.address, sourceId)

        return stored?.id ?: novels.insertNetworkNovel(listOf(SNovel(novel.address, novel.title, novel.cover)
            .toDomainNovel(sourceId))).single().id
    }

    /**
     * The chapter [ref] locates in [novelId]: the one stored at its address, or a provisional one made from the
     * locator, ranked by the server's order and dated before any news so that it never shows as an update. Either
     * way it learns its server id, under the lock every chapter writer of the novel holds.
     */
    suspend fun chapterOf(novelId: Long, ref: ChapterRefResponse): Long? = locks.withLock(novelId) {
        val favoriteAt = novels.getNovelById(novelId).favoriteAt

        handler.write {
            val chapterId = database.chapterQueries.getChapterByUrlAndNovelId(novelId, ref.address)
                .awaitAsOneOrNull()?.id ?: insertChapter(novelId, ref, favoriteAt)

            chapterId?.also { database.chapter_linkQueries.upsert(it, ref.chapterId, ref.ordinal.toLong()) }
        }
    }

    private suspend fun WriteScope.insertChapter(novelId: Long, ref: ChapterRefResponse, favoriteAt: Instant?): Long? {
        val now = clock.now()
        val dateFetch = minOf(favoriteAt ?: now, now) - 1.milliseconds

        return database.chapterQueries.insert(
            novelId = novelId,
            remoteUrl = ref.address,
            remoteName = ref.title,
            remoteScanlator = null,
            remoteChapterNumber = ref.number?.toDouble() ?: -1.0,
            remoteDateUpload = null,
            remoteOrder = -ref.ordinal.toLong(),
            remoteMemo = EMPTY_MEMO,
            stateDateFetch = dateFetch,
            stateProvisional = true,
        ).awaitAsOneOrNull()
    }

    private companion object {
        val EMPTY_MEMO = JsonObject(emptyMap())
    }
}
