// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/domain/chapter/interactor/SetReadStatus.kt.
// Modified for Novel Realm: manga renamed novel; the chapters are marked in one statement, whatever their number, and
// an unread chapter starts again from its beginning (the position kept in its own table) in the same transaction; the
// deletion of the downloads of chapters marked read is a hook the downloads give; the repository's failures propagate;
// the write is traced.
package com.novelrealm.mobile.core.data.chaptermark

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.database.trace.TraceSection
import com.novelrealm.mobile.core.database.trace.traced

/** What follows chapters marked read: Mihon's SetReadStatus deletes their downloads when the settings ask. */
fun interface MarkedReadHook {
    suspend fun onMarkedRead(chapters: List<Chapter>)
}

class SetReadStatus(
    private val chapterRepository: ChapterRepository,
    private val markedRead: MarkedReadHook = MarkedReadHook {},
) {

    /** Marks [chapters] read or unread, leaving out those already so: a tap that changes nothing writes nothing. */
    suspend fun await(read: Boolean, chapters: List<Chapter>): Result {
        val changed = chapters.filter { chapter ->
            if (read) !chapter.read else chapter.read || chapter.position != ChapterPosition.START
        }

        if (changed.isEmpty()) return Result.NoChapters

        val section = if (changed.size == 1) TraceSection.ReadOne else TraceSection.ReadMany

        traced(section) { chapterRepository.setRead(changed.map { it.id }, read) }

        if (read) markedRead.onMarkedRead(changed.map { it.copy(read = true) })

        return Result.Success
    }

    suspend fun await(novelId: Long, read: Boolean): Result =
        await(read, chapterRepository.getChaptersByNovelId(novelId))

    sealed interface Result {
        data object Success : Result
        data object NoChapters : Result
    }
}
