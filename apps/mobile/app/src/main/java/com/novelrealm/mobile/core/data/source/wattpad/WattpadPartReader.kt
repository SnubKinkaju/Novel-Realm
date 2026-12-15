package com.novelrealm.mobile.core.data.source.wattpad

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.HttpUrl
import org.jsoup.nodes.Document
import org.jsoup.nodes.Node

/** One later page of a part: its paragraphs, and the link to the page after it. */
private class PartPage(val paragraphs: List<Node>, val next: HttpUrl?)

/** Reads the pages of a part after its first, each fetched by [fetch] through the client of the source. */
internal class WattpadPartReader(private val fetch: suspend (HttpUrl) -> Document) {

    /**
     * The paragraphs of the pages after [first], the first page of the part [partId], in their order. A part the page
     * says has a single page, yet whose first page links to a second, as when the part grew, follows its links.
     */
    suspend fun laterParagraphs(first: Document, partId: String): List<Node> {
        val count = first.pageCountOf(partId)

        if (count != null && count > 1) return pages(first, partId, count)

        return first.nextPageOf(partId)?.let { laterParagraphs(it, partId, alreadyRead = 1) }.orEmpty()
    }

    // The pages after the first, when the page says how many the part has: asked at once, the pace of the client
    // spacing them, rather than each after the answer of the one before. A last page that still links further, as
    // when the part grew, goes on page after page.
    private suspend fun pages(first: Document, partId: String, count: Int): List<Node> {
        val second = first.nextPageOf(partId) ?: return emptyList()
        val pages = coroutineScope {
            (2..count).map { number -> async { partPage(second.pageOfPart(number), partId) } }.awaitAll()
        }

        val further = pages.last().next?.let { next -> laterParagraphs(next, partId, alreadyRead = count) }

        return pages.flatMap { it.paragraphs } + further.orEmpty()
    }

    private suspend fun partPage(url: HttpUrl, partId: String): PartPage {
        val page = fetch(url)
        val paragraphs = page.partParagraphs() ?: throw PageChangedException(url.toString(), "text of the part")

        return PartPage(paragraphs, page.nextPageOf(partId))
    }

    // Each page read from the link of the one before. Links that lead back to a page read, or on past the pages a part
    // is read in, never reach the last page: the part fails rather than end short.
    private suspend fun laterParagraphs(from: HttpUrl, partId: String, alreadyRead: Int): List<Node> = buildList {
        val read = mutableSetOf<HttpUrl>()
        var next: HttpUrl? = from

        while (next != null) {
            if (!read.add(next) || alreadyRead + read.size > MAX_PART_PAGES) {
                throw PageChangedException(next.toString(), "last page of the part")
            }

            val page = partPage(next, partId)

            addAll(page.paragraphs)
            next = page.next
        }
    }
}
