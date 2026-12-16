// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, data/src/main/java/tachiyomi/data/chapter/ChapterRepositoryImpl.kt
// (updateFromRemote) and domain/src/main/java/tachiyomi/domain/chapter/model/ChapterRemoteUpdate.kt.
// Modified for Novel Realm: manga renamed novel; a chapter the site stops listing may be kept, its marks intact, with
// the time it left the list; a chapter a complete list names again is listed again; a new chapter is provisional until
// a complete list names it; the marks of a renamed chapter carried over with their stamps; the number of blocks of a
// downloaded text; the end of a complete list (order, carry-over, duplicates read, the time it completed) and the
// chapters the server lists, each written as one transaction.
package com.novelrealm.mobile.core.data.chapter

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import com.novelrealm.mobile.core.data.link.ChapterLink
import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import com.novelrealm.mobile.core.database.write.WriteScope
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject

/** What a site now says of a chapter already stored. */
data class ChapterRemoteUpdate(
    val id: Long,
    val name: String,
    val scanlator: String?,
    val chapterNumber: Double,
    val dateUpload: Instant?,
    val sourceOrder: Long,
    val memo: JsonObject,
)

/**
 * The marks a renamed chapter takes from the row the site dropped: each one carried with the stamp it had there, or the
 * stamp of the transaction when it never had one ([readStamp] or [bookmarkStamp] at 0), and the old fetch date.
 */
data class CarriedMarks(
    val read: Boolean,
    val readStamp: Long,
    val bookmark: Boolean,
    val bookmarkStamp: Long,
    val dateFetch: Instant? = null,
)

/** A chapter a carry-over writes, and what it carries. */
data class CarriedChapter(val chapterId: Long, val marks: CarriedMarks)

/** The place a complete site list gives a chapter. */
data class ChapterOrder(val chapterId: Long, val sourceOrder: Long)

/**
 * One page or one end of a site list, written as one transaction: [deletedIds] go for good, [removedIds] stay with
 * their marks and leave the list at [removedAt], [listedIds] are confirmed by a complete list. [droppedIds] are those
 * a complete list no longer names: their queued downloads are cancelled, those holding nothing of the member's go for
 * good and the others leave the list at [removedAt]. An [added] chapter read is one whose number the member read
 * already: it is stored read, with the stamp of the transaction. A list that completed also writes [orders] and
 * [carried], and records the time it started as the novel's [completedAt].
 */
data class ChapterListChange(
    val added: List<Chapter> = emptyList(),
    val updated: List<ChapterRemoteUpdate> = emptyList(),
    val deletedIds: List<Long> = emptyList(),
    val removedIds: List<Long> = emptyList(),
    val removedAt: Instant? = null,
    val listedIds: List<Long> = emptyList(),
    val droppedIds: List<Long> = emptyList(),
    val orders: List<ChapterOrder> = emptyList(),
    val carried: List<CarriedChapter> = emptyList(),
    val completedAt: CompletedList? = null,
)

/** The novel whose site list completed, and the time that list started. */
data class CompletedList(val novelId: Long, val at: Instant)

/** A chapter the server lists that the device did not hold, with the server's id and number for it. */
data class ServerChapterRow(val chapter: Chapter, val serverChapterId: Long, val serverNumber: Long?)

/**
 * The chapters the server lists for a novel, written as one transaction: [added] are new provisional rows, [links] are
 * the server's ids of rows already stored, and [knownChapterId] the newest chapter the server told of.
 */
data class ServerChapterChange(
    val novelId: Long,
    val added: List<ServerChapterRow> = emptyList(),
    val links: List<ChapterLink> = emptyList(),
    val knownChapterId: Long? = null,
)

/**
 * The chapter list a site gives: the rows it compares, those the site stopped listing included, and its writes, the
 * only ones of the `remote_*` and `state_*` columns of a chapter.
 */
class ChapterListRepository(private val handler: DatabaseHandler) {

    /** Every row of a novel, the chapters the site stopped listing included, as a site list compares them. */
    suspend fun getAllChaptersByNovelId(novelId: Long): List<Chapter> = handler.await {
        chapterQueries.getAllChaptersByNovelId(novelId).awaitAsList().map { it.toChapter() }
    }

    /** The rows of [urls] in a novel, in one query, those the site stopped listing included. */
    suspend fun getChaptersByUrls(novelId: Long, urls: Collection<String>): List<Chapter> = handler.await {
        chapterQueries.getChaptersByNovelIdAndUrls(novelId, urls).awaitAsList().map { it.toChapter() }
    }

    /** The stamps of the read and bookmark marks of [chapterIds]: 0 for a mark never set. */
    suspend fun getMarkStamps(chapterIds: Collection<Long>): Map<Long, MarkStamps> = handler.await {
        chapterQueries.getMarkStamps(chapterIds).awaitAsList()
            .associate { it.id to MarkStamps(it.user_read_modified_at, it.user_bookmark_modified_at) }
    }

    /** Applies [change] and returns the chapters it added, with their ids, less those another writer stored first. */
    suspend fun updateFromRemote(change: ChapterListChange): List<Chapter> = handler.write {
        val queries = database.chapterQueries

        if (change.deletedIds.isNotEmpty()) queries.removeChaptersWithIds(change.deletedIds)

        if (change.removedIds.isNotEmpty()) queries.markRemoved(change.removedAt, change.removedIds)

        if (change.droppedIds.isNotEmpty()) drop(change.droppedIds, change.removedAt)

        if (change.listedIds.isNotEmpty()) queries.markListed(change.listedIds)

        change.updated.forEach { update ->
            queries.updateRemote(
                remoteName = update.name,
                remoteScanlator = update.scanlator,
                remoteChapterNumber = update.chapterNumber,
                remoteOrder = update.sourceOrder,
                remoteDateUpload = update.dateUpload,
                remoteMemo = update.memo,
                id = update.id,
            )
        }

        change.orders.forEach { queries.setOrder(it.sourceOrder, it.chapterId) }

        val added = change.added.mapNotNull { chapter -> insert(chapter)?.let { chapter.copy(id = it) } }
        val readIds = added.filter { it.read }.map { it.id }

        if (readIds.isNotEmpty()) queries.setRead(true, stamp, readIds)

        change.carried.forEach { carry(it.chapterId, it.marks) }

        change.completedAt?.let { complete(it) }

        added
    }

    /** Applies the server's list of a novel and returns the rows it added. */
    suspend fun insertServerChapters(change: ServerChapterChange): List<Chapter> = handler.write {
        val links = database.chapter_linkQueries
        val added = change.added.mapNotNull { row ->
            insert(row.chapter)?.let { id ->
                links.upsert(id, row.serverChapterId, row.serverNumber)
                row.chapter.copy(id = id)
            }
        }

        change.links.forEach { links.upsert(it.chapterId, it.serverChapterId, it.serverNumber) }
        change.knownChapterId?.let { database.novel_linkQueries.advanceKnownChapter(it, change.novelId) }

        added
    }

    /** The carry-over of a renamed chapter, a write of the member's marks like any other. */
    suspend fun carryOver(chapterId: Long, marks: CarriedMarks) = handler.write {
        carry(chapterId, marks)
    }

    suspend fun setBlockCount(chapterId: Long, blockCount: Long?) = handler.write {
        database.chapterQueries.setBlockCount(blockCount, chapterId)
    }

    private suspend fun WriteScope.insert(chapter: Chapter): Long? = database.chapterQueries.insert(
        novelId = chapter.novelId,
        remoteUrl = chapter.url,
        remoteName = chapter.name,
        remoteScanlator = chapter.scanlator,
        remoteChapterNumber = chapter.chapterNumber,
        remoteDateUpload = chapter.dateUpload,
        remoteOrder = chapter.sourceOrder,
        remoteMemo = chapter.memo,
        stateDateFetch = chapter.dateFetch,
        stateProvisional = chapter.provisional,
    ).awaitAsOneOrNull()

    private suspend fun WriteScope.drop(chapterIds: List<Long>, removedAt: Instant?) {
        database.download_queueQueries.remove(chapterIds)
        database.chapterQueries.deleteUnmarked(chapterIds)
        database.chapterQueries.markRemoved(removedAt, chapterIds)
    }

    private suspend fun WriteScope.carry(chapterId: Long, marks: CarriedMarks) {
        database.chapterQueries.carryOver(
            carryRead = marks.read,
            readStamp = marks.readStamp.takeIf { it > 0 || !marks.read } ?: stamp,
            carryBookmark = marks.bookmark,
            bookmarkStamp = marks.bookmarkStamp.takeIf { it > 0 || !marks.bookmark } ?: stamp,
            stateDateFetch = marks.dateFetch,
            id = chapterId,
        )

        if (marks.read || marks.bookmark) markDirty()
    }

    private suspend fun WriteScope.complete(list: CompletedList) {
        database.novelQueries.updateState(
            stateChapterLastUpdate = null,
            stateChapterNextUpdate = null,
            stateChapterFetchInterval = null,
            stateCoverLastModified = null,
            stateChapterListCompleteAt = list.at,
            stateLastOpenedAt = null,
            id = list.novelId,
        )
    }
}
