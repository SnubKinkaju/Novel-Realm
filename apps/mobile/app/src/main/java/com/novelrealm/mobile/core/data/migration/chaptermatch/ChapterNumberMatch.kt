// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/domain/migration/usecases/MigrateMangaUseCase.kt (the
// chapters of a migration).
// Modified for Novel Realm: one pure function, which the migration and the sync's migration record share; a target
// chapter that takes nothing is left out, rather than written unchanged.
package com.novelrealm.mobile.core.data.migration.chaptermatch

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterUpdate
import kotlin.time.Instant

/** What a target chapter takes from the old novel's: each value null where it takes none. */
data class ChapterMatch(val chapterId: Long, val read: Boolean?, val bookmark: Boolean?, val dateFetch: Instant?) {

    fun toChapterUpdate(): ChapterUpdate = ChapterUpdate(chapterId) {
        this@ChapterMatch.read?.let { read = it }
        this@ChapterMatch.bookmark?.let { bookmark = it }
        this@ChapterMatch.dateFetch?.let { dateFetch = it }
    }
}

/**
 * The marks of a migration, by chapter number: every [target] chapter whose recognized number is at most the highest
 * the member read in [previous] is read, and one of the same number as an old chapter takes its bookmark and fetch
 * date.
 */
object ChapterNumberMatch {

    fun match(previous: List<Chapter>, target: List<Chapter>): List<ChapterMatch> {
        val maxChapterRead = previous.filter { it.read }.maxOfOrNull { it.chapterNumber }
        val previousByNumber = previous.filter { it.isRecognizedNumber }.distinctBy { it.chapterNumber }
            .associateBy { it.chapterNumber }

        return target.filter { it.isRecognizedNumber }.mapNotNull { chapter ->
            val previousChapter = previousByNumber[chapter.chapterNumber]
            val read = maxChapterRead?.let { chapter.chapterNumber <= it }?.takeIf { it }

            if (previousChapter == null && read == null) return@mapNotNull null

            ChapterMatch(chapter.id, read, previousChapter?.bookmark, previousChapter?.dateFetch)
        }
    }
}
