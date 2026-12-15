// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4,
// lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/MadaraBase.kt: parseArchive, archiveManga,
// parseSearchCards, parseDetails, descriptionParagraphs and toStatus.
// Modified for Novel Realm: a class of its own reading the selectors and words of the theme and site files; a novel
// keyed by its path, its post id kept in its memo, so that a card without one is kept; the description as plain
// paragraphs; the alternative titles in their own field rather than in the description; the path of a page reached
// by its post id read from its canonical link.
package com.novelrealm.mobile.core.data.source.madara

import com.novelrealm.mobile.core.data.source.behaviour.ThumbnailTransform
import com.novelrealm.mobile.core.data.source.behaviour.applyTo
import com.novelrealm.mobile.core.data.source.behaviour.imageOf
import com.novelrealm.mobile.core.data.source.behaviour.read
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.novel.EMPTY_MEMO
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.online.paragraphsText
import com.novelrealm.mobile.core.data.source.theme.ThemeVocabulary
import com.novelrealm.mobile.core.data.source.wpmanga.postIdOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** The key of the memo of a novel that keeps its WordPress post id. */
private const val POST_ID = "id"

/** The attribute of a card that holds the post id of its novel. */
private const val POST_ID_ATTRIBUTE = "data-post-id"

/** A title ending in the type of the work, `Title >> NOVEL`. */
private val TYPE_SUFFIX = Regex("""\s*>>(?:\s*\S+)?$""")

/** The WordPress post id a card or a page of this novel showed, kept to find the novel once its path changed. */
val SNovel.postId: String? get() = (memo[POST_ID] as? JsonPrimitive)?.contentOrNull

/** Reads the pages of a site of Madara: its listings, the page of a novel and its genres, as [settings] say. */
class MadaraPages(settings: MadaraSettings, private val vocabulary: ThemeVocabulary) {

    private val catalogue = settings.catalogue
    private val details = settings.details
    private val thumbnails = details.thumbnailTransforms.map(ThumbnailTransform::of)

    /** The novels of an archive page or of the answer of `madara_load_more`, each card read by [card]. */
    fun archive(document: Document, card: (Element) -> SNovel? = ::card): List<SNovel> =
        document.select(catalogue.itemSelector).mapNotNull(card).distinctBy(SNovel::url)

    /** The novels of a search page of the theme, whose cards differ from those of the archive. */
    fun searchCards(document: Document, card: (Element) -> SNovel? = ::card): List<SNovel> =
        document.select(catalogue.searchCardSelector).mapNotNull(card).distinctBy(SNovel::url)

    /** Whether [document] has a link to a next page. */
    fun hasNextPage(document: Document): Boolean = document.selectFirst(catalogue.nextPageSelector) != null

    /**
     * The novel of [document], its page; [url] is the path the app keeps for it, the path of the page by default. A
     * page without a title is one the theme no longer reads.
     */
    fun details(document: Document, url: String = pathOf(document)): SNovel {
        val title = titleOf(document) ?: throw PageChangedException(document.location(), "novel title")

        return SNovel(
            url = url,
            title = title,
            thumbnailUrl = document.selectFirst(details.thumbnail)?.let(::thumbnailOf),
            author = namesOf(document, details.author),
            artist = namesOf(document, details.artist),
            status = document.select(details.status).lastOrNull()?.text()?.let(vocabulary::statusOf)
                ?: SNovel.Status.UNKNOWN,
            description = document.selectFirst(details.description)?.paragraphsText(),
            genres = genresOf(document),
            altTitles = details.altTitles.read(document, title, vocabulary),
            memo = postIdOf(document)?.let(::memoOf) ?: EMPTY_MEMO,
            initialized = true,
        )
    }

    /** The novel of [element], a card of a listing, or null when it links to none. */
    fun card(element: Element): SNovel? {
        val link = element.selectFirst(catalogue.itemLinkSelector)
        val path = link?.absUrl("href")?.toHttpUrlOrNull()?.encodedPath
        val postId = element.attr(POST_ID_ATTRIBUTE)
            .ifBlank { element.selectFirst("[$POST_ID_ATTRIBUTE]")?.attr(POST_ID_ATTRIBUTE) }

        return if (link == null || path == null) {
            null
        } else {
            SNovel(
                url = path,
                title = link.text(),
                thumbnailUrl = element.selectFirst("img")?.let(::thumbnailOf),
                memo = postId?.takeIf(String::isNotBlank)?.let(::memoOf) ?: EMPTY_MEMO,
            )
        }
    }

    /** The title of the novel of [document], or null when [document] is not the page of a novel. */
    fun titleOf(document: Document): String? =
        document.selectFirst(details.title)?.ownText()
            ?.let { if (details.titleHasTypeSuffix) it.replace(TYPE_SUFFIX, "") else it }
            ?.trim()
            ?.takeIf(String::isNotEmpty)

    private fun thumbnailOf(image: Element): String? =
        imageOf(image, details.imageAttributes)?.let(thumbnails::applyTo)

    private fun namesOf(document: Document, selector: String): String? =
        document.select(selector).eachText().filterNot(vocabulary::isPlaceholder).joinToString().ifBlank { null }

    private fun genresOf(document: Document): List<String> = buildList {
        addAll(document.select(details.genres).eachText())
        addAll(document.select(details.tags).eachText())
        document.selectFirst(details.type)?.text()?.takeIf(String::isNotEmpty)?.let(::add)
    }.distinctBy(String::lowercase)
}

/**
 * The path of [document], the page of a novel, as the app keeps it: that of its address, or of its canonical link when
 * it was reached by its post id, `/?p=101`, on a site that does not redirect it.
 */
fun pathOf(document: Document): String {
    val location = document.location().toHttpUrlOrNull()
    val canonical = document.selectFirst("link[rel=canonical]")?.absUrl("href")?.toHttpUrlOrNull()
    val url = location?.takeIf { it.encodedPath != "/" } ?: canonical ?: location

    return url?.encodedPath ?: document.location()
}

private fun memoOf(postId: String) = JsonObject(mapOf(POST_ID to JsonPrimitive(postId)))

