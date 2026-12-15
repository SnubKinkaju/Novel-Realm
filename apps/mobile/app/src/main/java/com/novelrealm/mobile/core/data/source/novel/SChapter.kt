// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, source-api/src/main/kotlin/eu/kanade/tachiyomi/source/model/SChapter.kt, in
// the constructor form of keiyoushi/extensions-source at f8ef75b4,
// core/src/main/kotlin/keiyoushi/source/model/SChapter.kt.
// Modified for Novel Realm: immutable, without the thumbnail of a comic chapter. [synced] follows Mihon's
// domain/src/main/java/eu/kanade/domain/chapter/interactor/SyncChaptersWithSource.kt and
// data/src/main/java/tachiyomi/data/chapter/ChapterSanitizer.kt, its runs of white space made one space.
package com.novelrealm.mobile.core.data.source.novel

import kotlinx.serialization.json.JsonObject

/**
 * A chapter as its source lists it. [url] is its address on the site without the domain; [chapterNumber] is -1 when
 * the site gives none; [dateUpload] is in epoch milliseconds, 0 when unknown. A source lists the newest chapter first.
 */
data class SChapter(
    val url: String,
    val name: String,
    val chapterNumber: Float = -1f,
    val scanlators: List<String> = emptyList(),
    val dateUpload: Long = 0,
    val memo: JsonObject = EMPTY_MEMO,
)

/** White space of any kind, the no-break space included, which a chapter name shows as one space. */
private val SPACES = Regex("""[\s\u00A0\u2000-\u200A\u202F\u205F\u3000]+""")

/** The characters Mihon's `ChapterSanitizer` trims off a chapter name, once its spaces are one. */
private const val NAME_TRIM = " -_,:"

/**
 * The chapters as Mihon's sync keeps them: each name with its runs of white space made one space, without the title
 * of the novel before it as words of their own, unless it is that title alone, nor the separators around it, and
 * the number [ChapterRecognition] reads from it where the source gives none.
 */
fun List<SChapter>.synced(novelTitle: String): List<SChapter> = map { chapter ->
    val spaced = chapter.name.replace(SPACES, " ").trim()
    val name = spaced.withoutTitle(novelTitle).trim { it in NAME_TRIM }.ifEmpty { spaced }
    val number = ChapterRecognition.parseChapterNumber(novelTitle, name, chapter.chapterNumber.toDouble())

    chapter.copy(name = name, chapterNumber = number.toFloat())
}

// Mihon removes the title as a mere prefix; a title that opens a word, as "Re" opens "Rebirth", stays here.
private fun String.withoutTitle(title: String): String {
    val wholeWords = getOrNull(title.length)?.isLetterOrDigit() != true

    return if (title.isNotEmpty() && startsWith(title) && wholeWords) removePrefix(title) else this
}
