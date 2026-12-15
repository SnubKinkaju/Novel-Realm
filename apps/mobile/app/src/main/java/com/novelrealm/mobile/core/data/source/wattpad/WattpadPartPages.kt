package com.novelrealm.mobile.core.data.source.wattpad

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.text.ChapterTextRules
import com.novelrealm.mobile.core.data.source.text.CleanupRules
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document
import org.jsoup.nodes.Node

/** The element of the page of a part that holds its paragraphs. */
private const val PART_BODY = "div.panel-reading pre"

/** What the page of a part sold for coins shows in place of its text. */
private const val PAYWALL = ".story-part-paywall"

/** The link of the page of a part to the same part in the app of the site. */
private const val APP_LINK = "link[rel=alternate][href^=android-app:]"

/** The segments of the address of a later page of a part: the part, `page` and the number. */
private const val PAGE_SEGMENTS = 3

/** The most pages a part is read in; the site cuts a part into pages of a few thousand characters. */
internal const val MAX_PART_PAGES = 50

/** The story and the part an address of the site's app opens, `android-app://wp.wattpad/wattpad/story/1/part/2`. */
private val APP_PART = Regex("""/story/(\d+)/part/(\d+)""")

/**
 * The text of a part: the paragraphs of the reading panel, without the placeholder of the audio player. The body
 * selector holds only on the page of a part, never on a notice or an error, so a short part, a poem or a note of its
 * writer, is a chapter of its own rather than a page that changed.
 */
internal val PART_TEXT = ChapterTextRules(
    bodySelectors = listOf(PART_BODY),
    minimumTextLength = 1,
    cleanup = CleanupRules().let { it.copy(removeElements = it.removeElements + ".trinityAudioPlaceholder") },
)

/** The id of the part at [path], `/123` or `/123-its-title`. */
internal fun partIdOf(path: String): String = path.removePrefix("/").substringBefore('/').substringBefore('-')

/** The id of the part an address of the site names, or null when it names another page, such as a story or a writer. */
internal fun partIdIn(path: String): String? = partIdOf(path).takeIf { it.isNotEmpty() && it.all(Char::isDigit) }

/** The id of the story of the part [partId], which its page names in its link to the app of the site. */
internal fun Document.storyIdOfPart(partId: String): String? = select(APP_LINK)
    .firstNotNullOfOrNull { APP_PART.find(it.attr("href")) }
    ?.takeIf { it.groupValues[2] == partId }
    ?.groupValues?.get(1)

/** Whether this page sells its part rather than shows it. */
internal fun Document.isPaywalled(): Boolean = selectFirst(PAYWALL) != null

/** Whether this page has the reading panel of a part, where its text is. */
internal fun Document.hasPartBody(): Boolean = selectFirst(PART_BODY) != null

/**
 * Copies of the paragraphs of this page, or null when it has no reading panel. The copies outlive the page, its
 * scripts and the data the site prefetches, a few hundred kilobytes that a long part would otherwise hold page after
 * page until its last.
 */
internal fun Document.partParagraphs(): List<Node>? = selectFirst(PART_BODY)?.childNodesCopy()

/**
 * The next page of the part [partId] after this one, `/<id>-<slug>/page/<n>` on the same host, or null on its last
 * page, which links to no next page or to the next part: only the slug address of a part serves its later pages.
 *
 * @throws PageChangedException when the link leads elsewhere, which would end the part before its last page
 */
internal fun Document.nextPageOf(partId: String): HttpUrl? {
    val link = selectFirst("link[rel=next]")?.attr("abs:href") ?: return null
    val next = link.toHttpUrlOrNull()?.takeIf { it.host == location().toHttpUrlOrNull()?.host }
    val linkedPart = next?.encodedPath?.let(::partIdIn)

    return when {
        next != null && next.isLaterPageOf(partId) -> next
        linkedPart != null && linkedPart != partId -> null
        else -> throw PageChangedException(location(), "next page of the part")
    }
}

/**
 * The number of pages of the part [partId], which the site writes into its page, in `window.prefetched` under
 * `part.<id>.metadata`, as `{"data":{"pages":n}}`; null when the page does not say. No recorded page of the site
 * carries this data yet, so the shape is read strictly: only the `pages` of the part itself, never one of the objects
 * nested in it, such as its story.
 */
internal fun Document.pageCountOf(partId: String): Int? {
    val key = "\"part.$partId.metadata\""
    val script = select("script").asSequence().map { it.data() }.firstOrNull { key in it }
    val part = script?.let { prefetchedObject(it, key) }?.get("data") as? JsonObject

    return (part?.get("pages") as? JsonPrimitive)?.intOrNull?.takeIf { it in 1..MAX_PART_PAGES }
}

/** The address of the page [number] of the part whose later page this address is, `/<id>-<slug>/page/<n>`. */
internal fun HttpUrl.pageOfPart(number: Int): HttpUrl =
    newBuilder().setPathSegment(PAGE_SEGMENTS - 1, number.toString()).build()

/** This page, with [later], the paragraphs of the next pages of its part, after its own. */
internal fun Document.withPages(later: List<Node>): Document = apply { selectFirst(PART_BODY)?.appendChildren(later) }

private fun HttpUrl.isLaterPageOf(partId: String): Boolean {
    val segments = pathSegments.dropLastWhile(String::isEmpty)

    return segments.size == PAGE_SEGMENTS && partIdOf(segments[0]) == partId && segments[1] == "page" &&
        segments[2].all(Char::isDigit)
}
