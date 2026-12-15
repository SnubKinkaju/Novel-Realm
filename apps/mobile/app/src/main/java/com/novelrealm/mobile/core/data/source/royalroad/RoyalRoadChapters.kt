package com.novelrealm.mobile.core.data.source.royalroad

import com.novelrealm.mobile.core.data.source.behaviour.markedLocked
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.novel.ChapterRecognition
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.theme.tryParseInstant
import kotlin.math.round
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import org.jsoup.nodes.Document

/** The assignment of the chapter list in a script of the page of a fiction, up to the bracket that opens it. */
private val CHAPTERS_ASSIGNMENT = Regex("""window\.chapters\s*=\s*\[""")

/** What a chapter whose title gives no greater number adds to the number of the chapter before it. */
private const val NEXT_STEP = 0.01

/** The decimals the server keeps of the number of a chapter. */
private const val HUNDREDTHS = 100.0

private val chaptersJson = Json { ignoreUnknownKeys = true }

/**
 * A chapter of `window.chapters`, oldest first, and [url] the address of its page with the slugs of the titles. The
 * site locks a chapter it sells in advance to the subscribers of the author: [isUnlocked] is false for the member, or
 * [subscriptionTiers] names the tiers that may read it.
 */
@Serializable
internal data class ChapterEntry(
    val id: Long? = null,
    val title: String = "",
    val date: String? = null,
    val url: String? = null,
    val isUnlocked: Boolean = true,
    val subscriptionTiers: JsonElement? = null,
) {
    val isLocked: Boolean get() = !isUnlocked || subscriptionTiers.namesTiers()
}

/**
 * Every chapter of the fiction at [fictionPath], newest first, from the script of [document], its page: each numbered
 * by its title, the address of its page kept, and those the site locks marked so that reading them fails at once.
 */
internal fun chaptersOf(document: Document, fictionPath: String): List<SChapter> {
    val entries = chapterArrayOf(document)?.let { decodeChapters(it, document) }?.filter { it.id != null }
        ?: throw PageChangedException(document.location(), "chapter list")
    val fictionTitle = document.selectFirst("div.fic-header h1")?.text().orEmpty()
    val numbers = numbersOf(entries.map { it.title.trim() }, fictionTitle)

    return entries.zip(numbers) { entry, number -> entry.toSChapter(fictionPath, number) }.asReversed()
}

/**
 * The numbers of the chapters titled [titles], oldest first: the number a title gives, as Mihon recognizes it, when it
 * is greater than that of the chapter before; otherwise a hundredth more than that one. The numbers always grow, so
 * the server keeps the chapters in the order of the site; and an author who numbers the chapters keeps their numbers
 * when another is deleted, so that the next one is still found newer than the last one the server holds. A fiction
 * whose titles give no number has the places of its chapters, from 1, which the notices of new chapters show.
 */
internal fun numbersOf(titles: List<String>, fictionTitle: String): List<Float> {
    val named = titles.map { hundredths(ChapterRecognition.parseChapterNumber(fictionTitle, it)) }

    if (named.none { it >= 0 }) return List(titles.size) { place -> place + 1f }

    var previous: Double? = null

    return named.map { number ->
        val kept = if (number >= 0 && number > (previous ?: -1.0)) number else hundredths((previous ?: 0.0) + NEXT_STEP)

        previous = kept
        kept.toFloat()
    }
}

private fun hundredths(number: Double): Double = round(number * HUNDREDTHS) / HUNDREDTHS

private fun decodeChapters(array: String, document: Document): List<ChapterEntry> = try {
    chaptersJson.decodeFromString(ListSerializer(ChapterEntry.serializer()), array)
} catch (failure: SerializationException) {
    throw PageChangedException(document.location(), "chapter list", failure)
}

private fun ChapterEntry.toSChapter(fictionPath: String, number: Float): SChapter {
    val chapter = SChapter(
        url = "$fictionPath/chapter/$id",
        name = title.trim(),
        chapterNumber = number,
        dateUpload = tryParseInstant(date),
        memo = memoOf(url?.takeIf { fictionPathOf(it) == fictionPath }),
    )

    return if (isLocked) chapter.markedLocked() else chapter
}

private fun JsonElement?.namesTiers(): Boolean = when (this) {
    null, JsonNull -> false
    is JsonArray -> isNotEmpty()
    else -> true
}

/** The array the script of [document] assigns to `window.chapters`, read up to its closing bracket. */
private fun chapterArrayOf(document: Document): String? = document.select("script").asSequence()
    .map { it.data() }
    .firstNotNullOfOrNull { script ->
        CHAPTERS_ASSIGNMENT.find(script)?.let { arrayAt(script, it.range.last) }
    }

// The titles of the chapters may hold brackets and semicolons, so the brackets are counted outside the strings.
private fun arrayAt(script: String, start: Int): String? {
    var depth = 0
    var inString = false
    var escaped = false

    for (index in start until script.length) {
        val character = script[index]

        when {
            escaped -> escaped = false
            inString -> {
                escaped = character == '\\'
                inString = character != '"'
            }

            character == '"' -> inString = true
            character == '[' -> depth++
            character == ']' -> depth--
        }

        if (depth == 0) return script.substring(start, index + 1)
    }

    return null
}
