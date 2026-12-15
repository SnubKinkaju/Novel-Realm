package com.novelrealm.mobile.core.data.source.lightnovelwp

import com.novelrealm.mobile.core.data.source.behaviour.ThumbnailTransform
import com.novelrealm.mobile.core.data.source.behaviour.applyTo
import com.novelrealm.mobile.core.data.source.behaviour.imageOf
import com.novelrealm.mobile.core.data.source.behaviour.read
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.online.paragraphsText
import com.novelrealm.mobile.core.data.source.theme.ThemeVocabulary
import java.util.Locale
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** One line of the info of a novel, `Status: Ongoing`: its label in lower case, and its value. */
private data class InfoLine(val label: String, val value: String)

/**
 * Reads the pages of a site of lightnovelwp: its listings and the page of a novel, as [settings] say. The details of a
 * novel are read in its series block alone, as keiyoushi's MangaThemesia reads them, since every post of the theme,
 * a chapter included, has an entry title.
 */
class LightNovelWpPages(settings: LightNovelWpSettings, private val vocabulary: ThemeVocabulary) {

    private val catalogue = settings.catalogue
    private val details = settings.details
    private val thumbnails = details.thumbnailTransforms.map(ThumbnailTransform::of)

    /** The novels of a listing or of a search, each card read by [card], and whether a next page follows. */
    fun listing(document: Document, card: (Element) -> SNovel? = ::card): NovelsPage = NovelsPage(
        document.select(catalogue.itemSelector).mapNotNull(card).distinctBy(SNovel::url),
        hasNextPage = document.selectFirst(catalogue.nextPageSelector) != null,
    )

    /** The title of the novel of [document], or null when [document] is not the page of a series. */
    fun titleOf(document: Document): String? = document.selectFirst(details.seriesBlock)?.let(::titleIn)

    /** The novel of [document], its page, kept at [url]; a page without a series title is one the theme lost. */
    fun details(document: Document, url: String): SNovel {
        val block = document.selectFirst(details.seriesBlock)
            ?: throw PageChangedException(document.location(), "series block")
        val title = titleIn(block) ?: throw PageChangedException(document.location(), "series title")
        val info = infoOf(block)

        return SNovel(
            url = url,
            title = title,
            thumbnailUrl = block.selectFirst(details.cover)?.let(::coverOf),
            author = info.valueOf(details.labels.author),
            artist = info.valueOf(details.labels.artist),
            status = (info.valueOf(details.labels.status) ?: block.selectFirst(details.status)?.text())
                ?.let(vocabulary::statusOf)
                ?: SNovel.Status.UNKNOWN,
            description = block.selectFirst(details.description)?.paragraphsText(),
            genres = block.select(details.genres).eachText().distinctBy { it.lowercase(Locale.ROOT) },
            altTitles = details.altTitles.read(block, title, vocabulary),
            initialized = true,
        )
    }

    /** The novel of [element], a card of a listing, or null when it links to none. */
    fun card(element: Element): SNovel? {
        val link = element.selectFirst(catalogue.itemLinkSelector) ?: return null
        val path = link.absUrl("href").toHttpUrlOrNull()?.encodedPath
        val title = link.attr("title").ifBlank { link.text() }.trim()

        return if (path == null || title.isEmpty()) {
            null
        } else {
            SNovel(url = path, title = title, thumbnailUrl = element.selectFirst("img")?.let(::coverOf))
        }
    }

    private fun titleIn(block: Element): String? =
        (block.selectFirst(details.title)?.text() ?: block.selectFirst(details.cover)?.attr("title"))
            ?.trim()
            ?.takeIf(String::isNotEmpty)

    private fun coverOf(image: Element): String? = imageOf(image, catalogue.imageAttributes)?.let(thumbnails::applyTo)

    // A line reads "Label: value", or holds the label in its first child and the value after it.
    private fun infoOf(block: Element): List<InfoLine> = block.select(details.info).mapNotNull { element ->
        val text = element.text()
        val label = if (':' in text) text.substringBefore(':') else element.children().firstOrNull()?.text()
        val value = label?.let { text.removePrefix(it).trimStart(':', ' ').trim() }

        if (label.isNullOrBlank() || value.isNullOrBlank()) null else InfoLine(label.trim().lowercase(), value)
    }

    private fun List<InfoLine>.valueOf(labels: List<String>): String? =
        firstOrNull { line -> labels.any { line.label.contains(it.lowercase()) } }
            ?.value
            ?.takeUnless(vocabulary::isPlaceholder)
}
