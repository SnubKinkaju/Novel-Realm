package com.novelrealm.mobile.core.data.source.wattpad

import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.theme.tryParseInstant
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** Where a story is, `/story/<id>`, which the site also serves with the slug of its title after the id. */
internal const val STORY_PATH = "/story/"

/** The fields of a story in a listing, which the site leaves out unless asked. */
internal const val LISTED_FIELDS = "stories(id,title,cover,user(name),completed)"

/** The fields of a story on its own, without its parts. */
internal const val STORY_FIELDS = "id,title,description,cover,user(name),completed,tags"

/** The fields of the parts of a story, which come all at once with it, in the order of reading. */
internal const val PART_FIELDS = "parts(id,title,createDate,draft)"

private val STORY_ID = Regex("""^/story/(\d+)""")

/**
 * The width of a cover in its address, `/cover/<id>-256-<key>.jpg`: the API gives that of a list, and the site serves
 * the same cover 512 pixels wide, which the page of a novel shows.
 */
private val LIST_COVER = Regex("""(/cover/\d+)-256-""")
private const val LARGE_COVER = "$1-512-"

/** A page of `/api/v3/stories`, with the address of the next page while there is one. */
@Serializable
internal data class StoryPage(val stories: List<ListedStory> = emptyList(), val nextUrl: String? = null)

@Serializable
internal data class ListedStory(
    val id: String = "",
    val title: String = "",
    val cover: String? = null,
    val user: Writer? = null,
    val completed: Boolean = false,
)

@Serializable
internal data class Writer(val name: String = "")

/** `/api/v3/stories/<id>`: a story and, when asked, its parts. */
@Serializable
internal data class Story(
    val title: String = "",
    val description: String? = null,
    val cover: String? = null,
    val user: Writer? = null,
    val completed: Boolean = false,
    val tags: List<String> = emptyList(),
    val parts: List<Part> = emptyList(),
)

/** A part of a story, its chapter; a draft is one its writer has not published. */
@Serializable
internal data class Part(
    val id: String = "",
    val title: String = "",
    val createDate: String? = null,
    val draft: Boolean = false,
)

/** The id of the story at [path], `/story/123` or `/story/123-its-title`, or null for another page of the site. */
internal fun storyIdOf(path: String): String? = STORY_ID.find(path)?.groupValues?.get(1)

internal fun ListedStory.toSNovel(): SNovel = SNovel(
    url = STORY_PATH + id,
    title = title.trim(),
    thumbnailUrl = cover?.ifBlank { null },
    author = user?.name?.ifBlank { null },
    status = completed.toStatus(),
)

internal fun Story.toSNovel(url: String): SNovel = SNovel(
    url = url,
    title = title.trim(),
    thumbnailUrl = cover?.ifBlank { null }?.replace(LIST_COVER, LARGE_COVER),
    author = user?.name?.ifBlank { null },
    status = completed.toStatus(),
    description = description?.trim()?.ifBlank { null },
    genres = tags.map(String::trim).filter(String::isNotEmpty).distinct(),
    initialized = true,
)

/**
 * The published parts, the newest first, as a source lists its chapters, without a number: a part has none of its
 * own, and its place moves whenever its writer inserts or unpublishes one, so a number by place would name another
 * part at the next check. A part is at `/<id>`, which the site serves without the slug of its title, so that a part
 * renamed keeps its address.
 */
internal fun Story.chapters(): List<SChapter> = parts.filter { !it.draft && it.id.isNotBlank() }
    .map { part ->
        SChapter(url = "/${part.id}", name = part.title.trim(), dateUpload = tryParseInstant(part.createDate))
    }
    .reversed()

// Wattpad knows only whether a story is complete; one that is not goes on.
private fun Boolean.toStatus(): SNovel.Status = if (this) SNovel.Status.COMPLETED else SNovel.Status.ONGOING

/**
 * The object under [key] in the data a page of the site prefetches for its reader, `window.prefetched = {...};`, or
 * null when [script] holds none. The script goes on past the object, with the data of the story and statements of its
 * own that the parser of JSON would refuse, so the object is cut at its matching brace first.
 */
internal fun prefetchedObject(script: String, key: String): JsonObject? {
    val keyAt = script.indexOf(key)
    val start = (keyAt + key.length until script.length).firstOrNull { !script[it].isWhitespace() && script[it] != ':' }
    val text = start?.takeIf { keyAt >= 0 && script[it] == '{' }?.let { objectAt(script, it) } ?: return null

    return try {
        Json.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
        null
    }
}

// The object that opens at [start], up to its matching brace. Braces inside strings, a title such as "{draft}", do
// not count.
private fun objectAt(script: String, start: Int): String? {
    var depth = 0
    var inString = false
    var escaped = false

    for (index in start until script.length) {
        val char = script[index]

        when {
            escaped -> escaped = false
            inString && char == '\\' -> escaped = true
            char == '"' -> inString = !inString
            inString -> Unit
            char == '{' -> depth++
            char == '}' && --depth == 0 -> return script.substring(start, index + 1)
        }
    }

    return null
}
