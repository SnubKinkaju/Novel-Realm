package com.novelrealm.mobile.core.data.migration.move

import com.novelrealm.client.model.ChapterPairRequest
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.ReadChapterResponse
import com.novelrealm.mobile.core.data.source.novel.SChapter
import java.net.URI

/** The most chapters the server carries in one move. */
const val MAX_MAPPED_CHAPTERS = 5_000

private const val NETWORK_PATH = "//"
private const val SECURE_SCHEME = "https:"

/** A chapter of the new edition as the server holds it, with the number its source gives it, null when none. */
data class TargetChapter(val id: Long, val ordinal: Int, val sourceNumber: Float?)

/**
 * The chapters of the new edition the server holds, each with the number its source gave it in [listed]: the server
 * stores the address of a chapter relative to its site, as the source lists it.
 */
fun targetChapters(held: List<ChapterResponse>, listed: List<SChapter>): List<TargetChapter> {
    val numbers = listed.associate { relativeAddress(it.url) to it.chapterNumber.takeIf { number -> number >= 0f } }

    return held.map { TargetChapter(it.id, it.chapterNumber, it.address?.let(::relativeAddress)?.let(numbers::get)) }
}

/**
 * Pairs each chapter the member opened or bookmarked in the old edition with the chapter of the new edition that bears
 * its number, as Mihon matches chapters by number: the number the source gives, else the place in the edition. A
 * chapter of the new edition takes one chapter at most, the first that names it. Past [MAX_MAPPED_CHAPTERS], the
 * highest numbers stay, where the member reads now.
 */
fun chapterMap(read: List<ReadChapterResponse>, target: List<TargetChapter>): List<ChapterPairRequest> {
    val byNumber = target.sortedBy { it.ordinal }.groupBy { it.sourceNumber ?: it.ordinal.toFloat() }
        .mapValues { (_, chapters) -> chapters.first().id }
    val taken = HashSet<Long>()
    val pairs = read.sortedBy { it.chapterNumber }.mapNotNull { chapter ->
        val number = chapter.sourceNumber?.toFloat() ?: chapter.chapterNumber.toFloat()

        byNumber[number]?.takeIf(taken::add)?.let { number to ChapterPairRequest(chapter.id, it) }
    }

    return pairs.sortedByDescending { it.first }.take(MAX_MAPPED_CHAPTERS).map { it.second }
}

/** Whether two addresses name the same page of a site, the one absolute and the other relative. */
fun sameAddress(first: String, second: String): Boolean = relativeAddress(first) == relativeAddress(second)

/** The address relative to its site, as the server keeps it: its path, query and fragment when it names a host. */
internal fun relativeAddress(address: String): String {
    val trimmed = address.trim()
    val absolute = if (trimmed.startsWith(NETWORK_PATH)) SECURE_SCHEME + trimmed else trimmed
    val page = runCatching { URI(absolute) }.getOrNull()?.takeIf { it.host != null } ?: return trimmed
    val path = page.rawPath?.ifEmpty { null } ?: "/"

    return path + page.rawQuery?.let { "?$it" }.orEmpty() + page.rawFragment?.let { "#$it" }.orEmpty()
}
