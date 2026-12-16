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
// SyncChaptersWithSource.kt (the carry-over of the marks of a deleted chapter to the new chapter of the same number).
// Modified for Novel Realm: the new row is written after it was stored, as a write of the member's marks: each mark
// carries the stamp it had on the old row, or the transaction's when it never had one; only marks that are set move,
// and the old row keeps its own.
package com.novelrealm.mobile.core.data.chaptersync

import com.novelrealm.mobile.core.data.chapter.CarriedChapter
import com.novelrealm.mobile.core.data.chapter.CarriedMarks
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.MarkStamps

/**
 * The marks a site's renamed chapters take from the rows it dropped: a [dropped] row and an [added] one of the same
 * recognized number are one chapter under a new address, as a Royal Road slug that changed.
 */
object ChapterCarryOver {

    /** What each of [added] takes from the [dropped] rows of its number, with the [stamps] of their marks. */
    fun carry(dropped: List<Chapter>, added: List<Chapter>, stamps: Map<Long, MarkStamps>): List<CarriedChapter> {
        val byNumber = dropped.filter { it.isRecognizedNumber }.groupBy { it.chapterNumber }

        return added.filter { it.isRecognizedNumber }.mapNotNull { chapter ->
            byNumber[chapter.chapterNumber]?.let { olds ->
                val marks = marksOf(olds, stamps)

                // A chapter stored read as a duplicate keeps its own mark
                CarriedChapter(chapter.id, if (chapter.read) marks.copy(read = false) else marks)
            }
        }
    }

    private fun marksOf(olds: List<Chapter>, stamps: Map<Long, MarkStamps>): CarriedMarks {
        val read = olds.filter { it.read }
        val bookmarked = olds.filter { it.bookmark }

        return CarriedMarks(
            read = read.isNotEmpty(),
            readStamp = read.maxOfOrNull { stamps[it.id]?.read ?: 0 } ?: 0,
            bookmark = bookmarked.isNotEmpty(),
            bookmarkStamp = bookmarked.maxOfOrNull { stamps[it.id]?.bookmark ?: 0 } ?: 0,
            // The old fetch date keeps the chapter out of the updates, as it was out already
            dateFetch = olds.minOf { it.dateFetch },
        )
    }
}
