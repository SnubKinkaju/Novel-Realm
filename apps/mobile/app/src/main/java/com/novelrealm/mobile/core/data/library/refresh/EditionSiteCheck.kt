package com.novelrealm.mobile.core.data.library.refresh

import com.novelrealm.client.model.EditionNewsResponse
import com.novelrealm.client.model.LibraryEditionResponse
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.catalogue.sourceResult
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.synced
import com.novelrealm.mobile.core.data.source.sheet.SheetReporter
import com.novelrealm.mobile.core.data.source.sheet.SourceSheet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What one check of an edition on its site gave: the days its chapters came out on, or why it failed. */
sealed interface SiteCheck {
    data class Reported(val uploadDays: List<LocalDate>) : SiteCheck

    data class Failed(val error: UpdateError) : SiteCheck
}

/**
 * Reads the chapters of an edition on its site and reports them to the server, as Mihon's `updateManga` with the
 * report in place of its database: the server adds the chapters it lacks and records the check, even when nothing is
 * new, so that the members who follow the edition skip its site for a while. [sources] gives the source of a site.
 */
class EditionSiteCheck(
    private val sources: suspend (String) -> CatalogueSource?,
    private val reporter: SheetReporter,
    private val zone: ZoneId,
) {
    /** Checks the edition of [novel], whose server state is [known]; its details are read again when [details]. */
    suspend fun check(novel: LibraryEditionResponse, known: EditionNewsResponse?, details: Boolean): SiteCheck {
        val edition = novel.edition
        val source = sources(edition.source) ?: return SiteCheck.Failed(UpdateError.SourceNotFound)
        val asked = SNovel(url = edition.address, title = novel.title)
        val read = sourceResult {
            val update = source.getNovelUpdate(asked, emptyList(), fetchDetails = details, fetchChapters = true)

            (if (details) update.novel() else asked) to update.chapters().synced(novel.title)
        }

        return read.fold({ (sheet, chapters) -> report(novel, sheet, chapters, known) },
            { SiteCheck.Failed(UpdateError.Site(it)) })
    }

    private suspend fun report(novel: LibraryEditionResponse, sheet: SNovel, chapters: List<SChapter>,
        known: EditionNewsResponse?): SiteCheck {
        if (chapters.isEmpty()) return SiteCheck.Failed(UpdateError.NoChapters)

        val edition = novel.edition
        val reported = sourceResult {
            reporter.report(SourceSheet(edition.source, edition.language, sheet, unheld(chapters, known)))
        }.getOrNull()

        return if (reported == null) SiteCheck.Failed(UpdateError.NotReported) else SiteCheck.Reported(
            chapters.mapNotNull { chapter ->
                chapter.dateUpload.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            },
        )
    }
}

/**
 * The chapters of [listed] the server does not hold yet, when the numbers tell: those after the latest number it holds,
 * if they are as many as the chapters the site lists beyond its count. Otherwise the whole list, which the server
 * sorts out by address, and always for a source that numbers none of its chapters: there a chapter published as
 * another is withdrawn leaves the count as it was, and only the addresses tell it apart.
 */
internal fun unheld(listed: List<SChapter>, known: EditionNewsResponse?): List<SChapter> {
    val latest = known?.latestNumber?.toFloat()
    val count = known?.chapterCount

    if (latest == null || count == null || listed.none { it.chapterNumber >= 0f }) return listed

    val newer = listed.filter { it.chapterNumber > latest }

    return if (newer.size >= listed.size - count) newer else listed
}
