// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/domain/chapter/interactor/
// SyncChaptersWithSource.kt (the comparison of the site's list with the stored chapters).
// Modified for Novel Realm: split between the pages of a paged list, which only add and update, and the end of a
// complete list, which alone drops, orders, lists again and carries marks over; the fetch dates of ChapterSyncDates; an
// unknown upload date stays unknown rather than taking the newest seen; a page leaves the place of a row the server
// listed, so that the rows do not move page by page.
package com.novelrealm.mobile.core.data.chaptersync

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterListChange
import com.novelrealm.mobile.core.data.chapter.ChapterOrder
import com.novelrealm.mobile.core.data.chapter.ChapterRemoteUpdate
import com.novelrealm.mobile.core.data.chapter.CompletedList
import com.novelrealm.mobile.core.data.chapter.MarkStamps
import com.novelrealm.mobile.core.data.novellookup.toChapter
import com.novelrealm.mobile.core.data.source.novel.SChapter

/**
 * What one list of [novelId] compares with: its [dates], and the numbers the member had read when it started, which a
 * new chapter of one of them is stored read under when [markDuplicateRead].
 */
data class ChapterSyncContext(
    val novelId: Long,
    val dates: ChapterSyncDates,
    val readNumbers: Set<Double>,
    val markDuplicateRead: Boolean,
)

/** The end of a complete list: the whole [list], every stored [rows], and the ids of the rows this list [added]. */
data class CompleteList(val list: List<SChapter>, val rows: List<Chapter>, val added: Set<Long>)

/** The comparison of a site's chapter list with the stored chapters, as the changes to write. */
object ChapterListDiff {

    /**
     * The chapters of a page, the [chapters] of the list from its [offset], against the [stored] rows of their
     * addresses: the new ones to add and the ones the site changed.
     */
    fun page(context: ChapterSyncContext, chapters: List<SChapter>, offset: Int, stored: Map<String, Chapter>):
        ChapterListChange {
        val added = mutableListOf<Chapter>()
        val updated = mutableListOf<ChapterRemoteUpdate>()

        chapters.forEachIndexed { i, sChapter ->
            val index = offset + i
            val row = stored[sChapter.url]
            // A row the server listed keeps its place until the complete list orders every row at once
            val order = row?.takeIf { it.provisional }?.sourceOrder ?: index.toLong()
            val chapter = sChapter.toChapter(context.novelId, order)

            when {
                row == null -> added += chapter.copy(
                    dateFetch = context.dates.dateFetch(index),
                    read = context.isRead(chapter),
                )
                ShouldUpdateDbChapter.await(row, chapter) -> updated += chapter.toRemoteUpdate(row.id)
            }
        }

        return ChapterListChange(added = added, updated = updated)
    }

    /** The rows a complete list no longer names, which have not left it already. */
    fun dropped(complete: CompleteList): List<Chapter> {
        val urls = complete.list.mapTo(HashSet()) { it.url }

        return complete.rows.filter { it.url !in urls && it.removedAt == null }
    }

    /**
     * The end of a complete list: the rows it no longer names dropped, those it names ordered as it orders them and
     * listed, the marks of the dropped rows carried to the rows this list added under their numbers, with the [stamps]
     * of those marks.
     */
    fun complete(context: ChapterSyncContext, complete: CompleteList, stamps: Map<Long, MarkStamps>):
        ChapterListChange {
        val order = complete.list.withIndex().associate { (index, chapter) -> chapter.url to index.toLong() }
        val listed = complete.rows.filter { it.url in order }
        val dropped = dropped(complete)

        return ChapterListChange(
            droppedIds = dropped.map { it.id },
            removedAt = context.dates.flowStart,
            listedIds = listed.filter { it.provisional || it.removedAt != null }.map { it.id },
            orders = listed.mapNotNull { row ->
                order.getValue(row.url).takeIf { it != row.sourceOrder }?.let { ChapterOrder(row.id, it) }
            },
            carried = ChapterCarryOver.carry(dropped, listed.filter { it.id in complete.added }, stamps),
            completedAt = CompletedList(context.novelId, context.dates.flowStart),
        )
    }

    private fun ChapterSyncContext.isRead(chapter: Chapter): Boolean =
        markDuplicateRead && chapter.isRecognizedNumber && chapter.chapterNumber in readNumbers

    private fun Chapter.toRemoteUpdate(id: Long) = ChapterRemoteUpdate(
        id = id,
        name = name,
        scanlator = scanlator,
        chapterNumber = chapterNumber,
        dateUpload = dateUpload,
        sourceOrder = sourceOrder,
        memo = memo,
    )
}
