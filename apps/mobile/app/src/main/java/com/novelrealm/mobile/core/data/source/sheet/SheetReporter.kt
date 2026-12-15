package com.novelrealm.mobile.core.data.source.sheet

import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel

/**
 * A novel read on a site, as the server keeps it: the [novel] at its address on the source of the site file [siteKey],
 * in [language], and its [chapters] as the site lists them.
 */
data class SourceSheet(val siteKey: String, val language: String, val novel: SNovel, val chapters: List<SChapter>)

/**
 * The work the server keeps for a reported sheet, the novel its page opens, and the edition of that source, with the
 * server's id and number of each reported chapter by its address as the server keeps it ([addressOf]). [created] says
 * the report created the work, which no member has read yet.
 */
data class ReportedSheet(
    val novelId: Long,
    val editionId: Long,
    val chapterIds: Map<String, Long> = emptyMap(),
    val numbers: Map<String, Int> = emptyMap(),
    val created: Boolean = false,
) {

    /** The server's id of the chapter the source lists at [url], once reported. */
    fun chapterIdOf(url: String): Long? = chapterIds[addressOf(url)]

    /** The number the server gives the chapter the source lists at [url], once reported. */
    fun numberOf(url: String): Int? = numbers[addressOf(url)]
}

/**
 * Reports a sheet to the server, which creates its work and edition the first time and adds the chapters it lacks,
 * then answers their ids; null when the server keeps no sheet for now. The library, the reader and the social tabs
 * need those ids.
 */
fun interface SheetReporter {
    suspend fun report(sheet: SourceSheet): ReportedSheet?
}

/** A reporter that reports nothing, for a build or a test without the server. */
object NoSheetReporter : SheetReporter {
    override suspend fun report(sheet: SourceSheet): ReportedSheet? = null
}

private val WEB_SCHEMES = listOf("http://", "https://")

/**
 * The address of a page as the server keeps it: a source's address of a page of its site, without the scheme and host
 * the server strips from it, so that a page asked about or found in a report's answer is named as the server names it.
 */
fun addressOf(url: String): String {
    val scheme = WEB_SCHEMES.firstOrNull { url.startsWith(it, ignoreCase = true) } ?: return url
    val path = url.indexOf('/', scheme.length)

    return if (path < 0) "/" else url.substring(path)
}
