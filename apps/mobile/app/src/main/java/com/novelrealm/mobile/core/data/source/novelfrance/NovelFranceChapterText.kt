package com.novelrealm.mobile.core.data.source.novelfrance

import com.novelrealm.mobile.core.data.source.behaviour.isLocked
import com.novelrealm.mobile.core.data.source.catalogue.ChapterTextException
import com.novelrealm.mobile.core.data.source.http.HttpException
import com.novelrealm.mobile.core.data.source.http.get
import com.novelrealm.mobile.core.data.source.http.parseAs
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.text.readableChapterBody
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_PAYMENT_REQUIRED
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val IMAGE = "image"

private val ACCESS_DENIED = setOf(HTTP_UNAUTHORIZED, HTTP_PAYMENT_REQUIRED, HTTP_FORBIDDEN)

@Serializable
private data class ChapterText(
    val title: String = "",
    val chapterNumber: Float? = null,
    val paragraphs: List<Paragraph> = emptyList(),
    val isPremium: Boolean = false,
    val freeAt: String? = null,
)

@Serializable
private data class Paragraph(val kind: String? = null, val content: String = "")

internal suspend fun NovelFranceSource.chapterText(chapter: SChapter): String {
    val address = getChapterUrl(chapter)
    val freeAt = (chapter.memo[FREE_AT] as? JsonPrimitive)?.contentOrNull

    if (chapter.isLocked && !released(freeAt)) throw ChapterTextException.Locked(address)

    val result = fetchText(chapter, address)

    if (result.isPremium && !released(result.freeAt)) throw ChapterTextException.Locked(address)

    return result.textAt(address)
}

private suspend fun NovelFranceSource.fetchText(chapter: SChapter, address: String): ChapterText {
    val novelSlug = chapter.url.removePrefix(NOVEL_PATH).substringBefore('/')
    val url = api(CHAPTERS, novelSlug, chapter.url.substringAfterLast('/'))

    return try {
        client.get(url, headers).parseAs<ChapterText>(novelFranceJson)
    } catch (failure: HttpException) {
        if (failure.code !in ACCESS_DENIED) throw failure

        throw ChapterTextException.Locked(address)
    }
}

// Some paragraphs have an index, others only a kind. The array gives the reading order in both cases.
// An image's content is a placeholder, and the chapter's top-level content can be null even with full text.
private fun ChapterText.textAt(address: String): String {
    val text = paragraphs.asSequence()
        .filterNot { it.kind == IMAGE }
        .map { readableChapterBody(it.content).trim() }
        .filter(String::isNotEmpty)
        .filterIndexed { index, paragraph -> index != 0 || !repeatsTitle(paragraph) }
        .joinToString("\n")

    return when {
        text.isNotEmpty() -> text
        paragraphs.any { it.kind == IMAGE } -> throw ChapterTextException.ImagesOnly(address)
        else -> throw ChapterTextException.Missing(address)
    }
}

private val TITLE_SPACES = Regex("""[\s\p{Zs}]+""")
private val HEADING_NUMBER = Regex(
    """^(?:(?:chapitre|chapter|ch\.?) )?(\d+(?:[.,]\d+)?)(?: *[:.\-–—] *| |$)""",
    RegexOption.IGNORE_CASE,
)

private fun String.normalizedTitle(): String = trim().replace(TITLE_SPACES, " ")

internal fun String.hasChapterNumber(chapterNumber: Float): Boolean =
    normalizedTitle().numberPrefix(chapterNumber) != null

// The heading can repeat the title alone or introduce it with the chapter's own number.
private fun ChapterText.repeatsTitle(paragraph: String): Boolean {
    val heading = title.normalizedTitle()
    val opening = paragraph.normalizedTitle()

    return heading.isNotBlank() && heading.withoutNumber(chapterNumber)
        .equals(opening.withoutNumber(chapterNumber), ignoreCase = true)
}

private fun String.withoutNumber(chapterNumber: Float?): String =
    numberPrefix(chapterNumber)?.let(::removePrefix) ?: this

private fun String.numberPrefix(chapterNumber: Float?): String? {
    val prefix = HEADING_NUMBER.find(this) ?: return null
    val number = prefix.groupValues[1].replace(',', '.').toFloatOrNull()

    return prefix.value.takeIf { number != null && number == chapterNumber }
}
