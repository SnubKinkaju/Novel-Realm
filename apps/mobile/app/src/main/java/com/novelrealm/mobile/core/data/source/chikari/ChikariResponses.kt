package com.novelrealm.mobile.core.data.source.chikari

import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.text.paragraphsOf
import com.novelrealm.mobile.core.data.source.theme.tryParseInstant
import java.math.BigDecimal
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.Jsoup

internal const val NOVEL_PATH = "/novels/"
private const val AUTHOR_ROLE = "author"
private const val ARTIST_ROLE = "artist"

/** A page of `/api/series`, the catalogue of the site. */
@Serializable
internal data class SeriesPage(val items: List<SeriesCard> = emptyList(), val total: Int = 0)

@Serializable
internal data class SeriesCard(
    val slug: String,
    val title: String = "",
    val status: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
)

/** `/api/novels/{slug}`, the page of a novel. */
@Serializable
internal data class NovelDetail(
    val title: String = "",
    val description: String? = null,
    val status: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    val genres: List<Genre> = emptyList(),
    val authors: List<Author> = emptyList(),
    @SerialName("alt_titles") val altTitles: List<String> = emptyList(),
)

/** A genre of a novel, and of `/api/genres`, the genres the search filters by. */
@Serializable
internal data class Genre(val slug: String = "", val name: String = "")

@Serializable
internal data class Author(val name: String = "", val role: String = "")

/** A page of `/api/novels/{slug}/chapters`, the newest chapter first. */
@Serializable
internal data class ChapterPage(val items: List<ChapterEntry> = emptyList(), val total: Int = 0)

/** A chapter of the list; its number comes as a JSON number or as a string. */
@Serializable
internal data class ChapterEntry(
    val number: JsonPrimitive? = null,
    val title: String = "",
    @SerialName("created_at") val createdAt: String? = null,
)

/** `/api/novels/{slug}/chapters/{number}/read`, the text of a chapter. */
@Serializable
internal data class ChapterText(val body: String = "", val locked: Boolean = false)

/**
 * A tag of text a body may carry, with attributes that have values; any other angle bracket is the text's own, as in
 * `<Skill Acquired>` or `<I am here>`.
 */
private const val TEXT_TAG = "/?(?:p|br|strong|b|em|i|u|s|span|div|h[1-6]|hr|blockquote|sup|sub|small|center)" +
    """(?:\s+[a-zA-Z-]+=(?:"[^"]*"|'[^']*'|[^\s"'<>]+))*\s*/?>"""

private val MARKUP = Regex("<$TEXT_TAG", RegexOption.IGNORE_CASE)

private val TEXT_BRACKET = Regex("<(?!$TEXT_TAG)", RegexOption.IGNORE_CASE)

/**
 * The text of the chapter: its body as the site serves it, unless the body carries markup, as `<strong>` around a
 * heading, which is then read as HTML, each of its lines a paragraph, so that no tag shows as text.
 */
internal fun ChapterText.readableBody(): String {
    if (!MARKUP.containsMatchIn(body)) return body

    val lines = body.replace(TEXT_BRACKET, "&lt;").replace("\r\n", "\n").replace("\n", "<br>")

    return paragraphsOf(Jsoup.parseBodyFragment(lines).body(), stripInvisible = false, promotional = emptyList())
        .joinToString("\n")
}

internal fun SeriesCard.toSNovel(): SNovel = SNovel(
    url = NOVEL_PATH + slug,
    title = title,
    thumbnailUrl = coverUrl?.ifBlank { null },
    status = status.toStatus(),
)

internal fun NovelDetail.toSNovel(url: String): SNovel = SNovel(
    url = url,
    title = title,
    thumbnailUrl = coverUrl?.ifBlank { null },
    artist = authors.firstOrNull { it.role.equals(ARTIST_ROLE, ignoreCase = true) && it.name.isNotBlank() }?.name,
    author = authors.authorName(),
    status = status.toStatus(),
    description = description?.ifBlank { null },
    genres = genres.map { it.name }.filter { it.isNotBlank() },
    altTitles = altTitles.filter { it.isNotBlank() && it != title },
    initialized = true,
)

/** The chapter of [slug], or null without a number: the site serves a chapter only by its number. */
internal fun ChapterEntry.toSChapter(slug: String): SChapter? = plainNumber(number)?.let { plain ->
    SChapter(
        url = "$NOVEL_PATH$slug/$plain",
        name = title,
        chapterNumber = plain.toFloat(),
        dateUpload = tryParseInstant(createdAt),
    )
}

// As the API's adapter: the first author whose role is author, else the first named.
private fun List<Author>.authorName(): String? {
    val named = filter { it.name.isNotBlank() }

    return (named.firstOrNull { it.role.equals(AUTHOR_ROLE, ignoreCase = true) } ?: named.firstOrNull())?.name
}

/** `12` for `12.0` or `"12.00"`, as the address of a chapter writes it; null when it is no number. */
private fun plainNumber(number: JsonPrimitive?): String? = try {
    number?.contentOrNull?.let { BigDecimal(it).stripTrailingZeros().toPlainString() }
} catch (_: NumberFormatException) {
    null
}

private fun String?.toStatus(): SNovel.Status = when (this?.lowercase()) {
    "ongoing", "releasing" -> SNovel.Status.ONGOING
    "completed" -> SNovel.Status.COMPLETED
    "hiatus" -> SNovel.Status.ON_HIATUS
    "cancelled", "dropped" -> SNovel.Status.CANCELLED
    else -> SNovel.Status.UNKNOWN
}
