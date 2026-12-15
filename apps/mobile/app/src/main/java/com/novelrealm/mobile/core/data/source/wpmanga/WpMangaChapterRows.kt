// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4,
// lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/MadaraBase.kt: parseChapterList and
// chapterFromElement, with their selectors.
// Modified for Novel Realm: the selectors read from the theme and site files; a chapter keeps the path of its own
// link, as Mihon's chapters do, rather than its slug and the path of its novel in its memo; the rows of locked
// chapters left out or marked locked, as the site file says; and the order of a site that lists its oldest chapter
// first turned round.
package com.novelrealm.mobile.core.data.source.wpmanga

import com.novelrealm.mobile.core.data.source.behaviour.LockedChapterRule
import com.novelrealm.mobile.core.data.source.behaviour.LockedMode
import com.novelrealm.mobile.core.data.source.behaviour.markedLocked
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.urlWithoutDomain
import com.novelrealm.mobile.core.data.source.theme.ChapterDateFormat
import com.novelrealm.mobile.core.data.source.theme.ChapterDateReader
import kotlinx.serialization.Serializable
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * How a site of WP Manga lists the chapters of a novel, `chapters` in a theme or site file: where the list comes
 * from, its rows, the link, name and date of each, the order of the list and its locked chapters.
 */
@Serializable
data class WpMangaChapterRules(
    val mode: ChapterMode = ChapterMode.PAGE,
    val pageParam: String = "t",
    val listSelector: String = "li.wp-manga-chapter",
    val urlSelector: String = "a",
    val nameSelector: String? = null,
    val dateSelector: String = "span.chapter-release-date",
    val date: ChapterDateFormat = ChapterDateFormat(),
    val reverse: Boolean = false,
    val locked: LockedChapterRule = LockedChapterRule(),
)

/** Reads the chapter rows of a page as [rules] say, newest first, their dates with [dates]. */
class WpMangaChapterRows(private val rules: WpMangaChapterRules, private val dates: ChapterDateReader) {

    /** The chapters of [document], each row read by [row]. */
    fun parse(document: Document, row: (Element) -> SChapter? = ::chapterOf): List<SChapter> {
        val chapters = document.select(rules.listSelector).mapNotNull(row)

        return dates.placeInYears(if (rules.reverse) chapters.asReversed() else chapters)
    }

    /**
     * The chapter of [row], or null when it has no address or is a locked chapter the site hides. A locked premium
     * chapter links to "#" until it is bought, which would resolve to the address of the page.
     */
    fun chapterOf(row: Element): SChapter? {
        val link = row.selectFirst(rules.urlSelector)?.takeUnless { rules.locked.hasNoAddress(it.attr("href")) }
        val url = link?.absUrl("href")?.takeIf(String::isNotBlank)?.let(::urlWithoutDomain)
        val locked = rules.locked.locks(row)
        val hidden = locked && rules.locked.mode == LockedMode.HIDE

        return if (link == null || url == null || hidden) {
            null
        } else {
            val chapter = SChapter(url = url, name = nameOf(row, link), dateUpload = dates.read(dateOf(row)))

            if (locked) chapter.markedLocked() else chapter
        }
    }

    private fun nameOf(row: Element, link: Element): String =
        rules.nameSelector?.let { row.selectFirst(it)?.text() }?.takeIf(String::isNotBlank) ?: link.text()

    // The "new" badge carries the date in its alt, a recent row in the title of a link, the others in their text.
    private fun dateOf(row: Element): String? =
        row.selectFirst("img:not(.thumb)")?.attr("alt")?.takeIf(String::isNotBlank)
            ?: row.selectFirst("span a")?.attr("title")?.takeIf(String::isNotBlank)
            ?: row.selectFirst(rules.dateSelector)?.text()
}

