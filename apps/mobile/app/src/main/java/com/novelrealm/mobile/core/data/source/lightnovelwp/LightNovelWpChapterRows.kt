package com.novelrealm.mobile.core.data.source.lightnovelwp

import com.novelrealm.mobile.core.data.source.behaviour.LockedMode
import com.novelrealm.mobile.core.data.source.behaviour.markedLocked
import com.novelrealm.mobile.core.data.source.novel.ChapterRecognition
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.urlWithoutDomain
import com.novelrealm.mobile.core.data.source.theme.ChapterDateReader
import java.util.Locale
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** What separates the name of the novel from that of the chapter, `Novel - Chapter 3`. */
private const val SEPARATORS = " -\u2013\u2014:|"

/**
 * Reads the chapter list of the page of a novel of lightnovelwp, `.eplister`, as [rules] say: one row a chapter, all
 * in the page, newest first; their dates with [dates], and their numbers from the number the row shows, or else its
 * name, as Mihon's [ChapterRecognition] reads them.
 */
class LightNovelWpChapterRows(private val rules: LightNovelWpChapters, private val dates: ChapterDateReader) {

    private val freePrices = rules.freePrices.map { it.lowercase(Locale.ROOT) }

    /**
     * The chapters of [document], the page of the novel [novelTitle], whose name their titles may start with, each row
     * read by [row].
     */
    fun parse(
        document: Document,
        novelTitle: String,
        row: (Element, String) -> SChapter? = ::chapterOf,
    ): List<SChapter> {
        val chapters = document.select(rules.listSelector).mapNotNull { row(it, novelTitle) }

        return dates.placeInYears(if (rules.reverse) chapters.asReversed() else chapters)
    }

    /** The chapter of [row], a row of the list of the novel [novelTitle], or null when the site hides it. */
    fun chapterOf(row: Element, novelTitle: String): SChapter? {
        val link = row.selectFirst("a[href]")?.takeUnless { rules.locked.hasNoAddress(it.attr("href")) }
        val number = row.selectFirst(rules.numberSelector)?.text().orEmpty()
        val paid = isPaid(row, number)

        if (link == null || paid && rules.locked.mode == LockedMode.HIDE) return null

        val name = nameOf(row, number, novelTitle)
        val chapter = SChapter(
            url = urlWithoutDomain(link.absUrl("href")),
            name = name,
            chapterNumber = ChapterRecognition.parseChapterNumber(novelTitle, number.ifBlank { name }).toFloat(),
            dateUpload = dates.read(row.selectFirst(rules.dateSelector)?.text()),
        )

        return if (paid) chapter.markedLocked() else chapter
    }

    // A chapter is free when its price is empty or says so, and its number shows no lock.
    private fun isPaid(row: Element, number: String): Boolean {
        val price = row.selectFirst(rules.priceSelector)?.text()?.trim()?.lowercase(Locale.ROOT).orEmpty()

        return rules.paidMark in number || price.isNotEmpty() && price !in freePrices || rules.locked.locks(row)
    }

    private fun nameOf(row: Element, number: String, novelTitle: String): String {
        val title = row.selectFirst(rules.titleSelector)?.text().orEmpty().trim()
        val withoutNovel = if (novelTitle.isNotBlank() && title.startsWith(novelTitle, ignoreCase = true)) {
            title.substring(novelTitle.length).trimStart { it in SEPARATORS }
        } else {
            title
        }

        return withoutNovel.ifBlank { number.replace(rules.paidMark, "").trim() }
    }
}
