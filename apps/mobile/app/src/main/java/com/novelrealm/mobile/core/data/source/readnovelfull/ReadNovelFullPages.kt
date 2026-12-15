package com.novelrealm.mobile.core.data.source.readnovelfull

import com.novelrealm.mobile.core.data.source.behaviour.imageOf
import com.novelrealm.mobile.core.data.source.behaviour.markedLocked
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.novel.ChapterRecognition
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.urlWithoutDomain
import com.novelrealm.mobile.core.data.source.text.paragraphsOf
import com.novelrealm.mobile.core.data.source.theme.StatusWords
import com.novelrealm.mobile.core.data.source.theme.ThemeVocabulary
import java.util.Locale
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

private const val ROW = ".list-novel .row"
private const val ROW_LINK = "h3.novel-title a[href]"
private const val ROW_COVER = "img.cover"
private const val NEXT_PAGE = "ul.pagination li.next:not(.disabled)"
private const val TITLE = "h3.title"
private const val COVER = ".book img"
private const val INFO_LINE = "ul.info-meta > li"
private const val DESCRIPTION = ".desc-text"
private const val NOVEL_ID = "#rating[data-novel-id]"
private const val NOVEL_ID_ATTRIBUTE = "data-novel-id"

/** The links of the chapter archive: in a `ul.list-chapter`, or in the template the site's script spreads out. */
private const val CHAPTER_LINK = "ul.list-chapter li a[href], li[data-chapter-item] a[href]"

/** The labels of the lines of a novel's page, in lower case and without their colon. */
private const val ALTERNATIVE_NAMES = "alternative names"
private const val AUTHOR = "author"
private const val GENRE = "genre"
private const val STATUS = "status"

private const val ALTERNATIVE_NAMES_SEPARATOR = ','
private const val PARAGRAPH_BREAK = "\n\n"

private val IMAGE_ATTRIBUTES = listOf("data-src", "src")

private val VOCABULARY = ThemeVocabulary(
    status = StatusWords(
        completed = listOf("completed"),
        ongoing = listOf("ongoing"),
        hiatus = listOf("hiatus"),
        cancelled = listOf("dropped", "cancelled"),
    ),
)

/**
 * Reads the pages of a site of the readnovelfull template: its listings, the page of a novel, the chapter archive and
 * the page of a chapter. [coverOf] turns the address of a cover into the one to show; a row of the archive matching
 * [lockedChapterSelector] is a chapter the site sells; [isLockedPage] tells a chapter's page that asks to buy it. A
 * listing and the archive take the function that reads each of their rows, the hook of the source a site may change.
 */
class ReadNovelFullPages(
    private val coverOf: (String) -> String = { it },
    private val lockedChapterSelector: String? = null,
    val isLockedPage: (Document) -> Boolean = { false },
) {

    /** The novels of a listing or of a search, each read by [card], and whether a next page follows. */
    fun listing(document: Document, card: (Element) -> SNovel? = ::card): NovelsPage = NovelsPage(
        document.select(ROW).mapNotNull(card).distinctBy(SNovel::url),
        hasNextPage = document.selectFirst(NEXT_PAGE) != null,
    )

    /** The novel of [document], its page, kept at [url]; a page without a title is one the source no longer reads. */
    fun details(document: Document, url: String): SNovel {
        val title = document.selectFirst(TITLE)?.text()?.trim()?.takeIf(String::isNotEmpty)
            ?: throw PageChangedException(document.location(), "novel title")
        val info = document.select(INFO_LINE).associateBy(::labelOf)

        return SNovel(
            url = url,
            title = title,
            thumbnailUrl = document.selectFirst(COVER)?.let(::imageAddressOf),
            author = info[AUTHOR]?.let(::valueOf),
            status = info[STATUS]?.let(::valueOf)?.let(VOCABULARY::statusOf) ?: SNovel.Status.UNKNOWN,
            description = document.selectFirst(DESCRIPTION)?.let(::descriptionOf),
            genres = info[GENRE]?.select("a")?.eachText().orEmpty(),
            altTitles = info[ALTERNATIVE_NAMES]?.let(::valueOf)
                ?.split(ALTERNATIVE_NAMES_SEPARATOR)
                ?.map(String::trim)
                ?.filter { it.isNotEmpty() && !it.equals(title, ignoreCase = true) }
                .orEmpty(),
            initialized = true,
        )
    }

    /** The id of the novel of [document], its page, which the chapter archive takes. */
    fun novelIdOf(document: Document): String? =
        document.selectFirst(NOVEL_ID)?.attr(NOVEL_ID_ATTRIBUTE)?.trim()?.takeIf(String::isNotEmpty)

    /**
     * Every chapter of the archive of the novel [novelTitle], each read by [chapter], newest first, as a source lists
     * them: the site lists the oldest first.
     */
    fun chapters(
        document: Document,
        novelTitle: String,
        chapter: (Element, String) -> SChapter? = ::chapterOf,
    ): List<SChapter> =
        document.select(CHAPTER_LINK).mapNotNull { chapter(it, novelTitle) }.distinctBy(SChapter::url).reversed()

    /** The novel of [row], a row of a listing. */
    fun card(row: Element): SNovel? {
        val link = row.selectFirst(ROW_LINK) ?: return null
        val title = link.attr("title").ifBlank { link.text() }.trim()

        return title.takeIf(String::isNotEmpty)?.let {
            SNovel(
                url = urlWithoutDomain(link.absUrl("href")),
                title = it,
                thumbnailUrl = row.selectFirst(ROW_COVER)?.let(::imageAddressOf),
            )
        }
    }

    /** The chapter of [link], a link of the archive of the novel [novelTitle], numbered by its name as Mihon does. */
    fun chapterOf(link: Element, novelTitle: String): SChapter? {
        val name = link.attr("title").ifBlank { link.text() }.trim()
        val url = link.absUrl("href").takeIf(String::isNotEmpty) ?: return null
        val chapter = SChapter(
            url = urlWithoutDomain(url),
            name = name,
            chapterNumber = ChapterRecognition.parseChapterNumber(novelTitle, name).toFloat(),
        )

        val sold = lockedChapterSelector?.let { link.closest("li")?.selectFirst(it) } != null

        return if (sold) chapter.markedLocked() else chapter
    }

    private fun imageAddressOf(image: Element): String? = imageOf(image, IMAGE_ATTRIBUTES)?.let(coverOf)

    private fun labelOf(line: Element): String =
        line.selectFirst("h3")?.text().orEmpty().trim().trimEnd(':').trim().lowercase(Locale.ROOT)

    // A line holds its label in an h3, then its value: links, or text.
    private fun valueOf(line: Element): String? {
        val links = line.select("a").eachText().filter(String::isNotBlank)
        val value = if (links.isEmpty()) line.ownText() else links.joinToString(", ")

        return value.trim().takeIf(String::isNotEmpty)
    }

    private fun descriptionOf(element: Element): String? =
        paragraphsOf(element, stripInvisible = true, promotional = emptyList())
            .joinToString(PARAGRAPH_BREAK)
            .takeIf(String::isNotEmpty)
}
