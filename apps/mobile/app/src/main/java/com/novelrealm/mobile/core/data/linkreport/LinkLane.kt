package com.novelrealm.mobile.core.data.linkreport

import com.novelrealm.client.api.SheetApi
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.chaptersync.ChapterSyncInput
import com.novelrealm.mobile.core.data.chaptersync.SyncChaptersWithSource
import com.novelrealm.mobile.core.data.link.LinkFailure
import com.novelrealm.mobile.core.data.link.LinkJob
import com.novelrealm.mobile.core.data.link.LinkJobRepository
import com.novelrealm.mobile.core.data.link.LinkRepository
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.sheetreport.SourceSheet
import com.novelrealm.mobile.core.data.sheetreport.chaptersToReport
import com.novelrealm.mobile.core.data.source.catalogue.Source
import com.novelrealm.mobile.core.database.write.NovelWriteLocks
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Instant

/** The site a novel is reported under: its family's [key] and language, and its source when installed. */
class LaneSite(val key: String, val language: String, val source: Source?)

/**
 * What the link lane reads and writes, all on the open profile's database, the [sites] of its novels, and the work a
 * migration [movedFrom] to a novel, which its first report joins.
 */
data class LinkLaneParts(
    val jobs: LinkJobRepository,
    val novels: NovelRepository,
    val chapters: ChapterRepository,
    val links: LinkRepository,
    val sites: suspend (Novel) -> LaneSite?,
    val sync: SyncChaptersWithSource,
    val movedFrom: suspend (family: String, url: String) -> Long?,
)

/**
 * Drains `link_job`, the most urgent novel first: each is reported to the server with its chapters, so that the
 * community surfaces can reach it. A novel whose site list is not complete has it completed first, so that a first
 * report never carries a partial paged list, which would mark the chapters reported later as listed late.
 */
class LinkLane(private val parts: LinkLaneParts, api: SheetApi, locks: NovelWriteLocks,
    private val clock: Clock = Clock.System) {

    private val reporter = SheetReporter(api, parts.links, locks)

    /** Reports every due novel while [open] holds, the profile the work started under still being the one open. */
    suspend fun drain(open: suspend () -> Boolean) {
        var due = parts.jobs.dueJobs(clock.now(), BATCH)

        while (due.isNotEmpty() && open()) {
            due.takeWhile { open() }.forEach { run(it) }
            due = parts.jobs.dueJobs(clock.now(), BATCH)
        }
    }

    /** When the next job is due, for the lane to sleep until then. */
    suspend fun nextAt(): Instant? = parts.jobs.nextAt()

    private suspend fun run(job: LinkJob) {
        val outcome = try {
            report(job.novelId)
        } catch (failure: IOException) {
            LinkOutcome.Later(failure.message.orEmpty())
        } catch (failure: IllegalStateException) {
            LinkOutcome.Later(failure.message.orEmpty())
        }

        val now = clock.now()

        when (outcome) {
            LinkOutcome.Linked -> parts.jobs.remove(job.novelId)
            is LinkOutcome.Later ->
                parts.jobs.recordFailure(job.novelId, LinkFailure(LinkBackoff.later(now, job.attempts), outcome.error))
            is LinkOutcome.Refused ->
                parts.jobs.recordFailure(job.novelId, LinkFailure(LinkBackoff.refused(now), outcome.error, now))
        }
    }

    private suspend fun report(novelId: Long): LinkOutcome {
        val novel = parts.novels.getNovelOrNull(novelId)
        val sheet = novel?.let { sheetOf(it) }

        return when {
            novel == null -> LinkOutcome.Linked
            sheet == null -> LinkOutcome.Later(NO_LIST)
            sheet.chapters.isEmpty() && parts.links.getNovelLink(novelId)?.serverEditionId != null -> LinkOutcome.Linked
            else -> reporter.report(novelId, sheet)
        }
    }

    /** The sheet of [novel] once its site list is complete, with the chapters this report sends; null before. */
    private suspend fun sheetOf(novel: Novel): SourceSheet? {
        val site = parts.sites(novel)
        val listed = site?.source?.let { completeList(novel, it) } ?: return null
        val linked = parts.links.getChapterLinks(novel.id).mapTo(HashSet()) { it.chapterId }
        val chapters = chaptersToReport(parts.chapters.getChaptersByNovelId(novel.id), linked)

        // A first report of a migration's target joins the work of the novel it was moved from
        val known = parts.links.getNovelLink(novel.id)?.serverNovelId != null
        val joinWorkId = if (known) null else parts.movedFrom(site.key, novel.url)

        return SourceSheet(site.key, site.language, listed, chapters, joinWorkId)
    }

    private suspend fun completeList(novel: Novel, source: Source): Novel? {
        if (novel.chapterListCompleteAt != null) return novel

        parts.sync.await(ChapterSyncInput(novel, source))

        return parts.novels.getNovelById(novel.id).takeIf { it.chapterListCompleteAt != null }
    }

    private companion object {
        const val BATCH = 20L
        const val NO_LIST = "The site list of the novel is not complete"
    }
}
