package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.NovelReadingShown
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SourceSheet
import com.novelrealm.mobile.core.data.source.sheet.addressOf
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** As many characters of a chapter's name as the server keeps for its title. */
private const val TITLE_WIDTH = 255

/** What the page of a novel of the server draws at once when it opens: the novel, its chapters, the member's marks. */
class ServerNovelPage(
    val novels: NovelRepository,
    val chapters: ChapterRepository,
    val activity: ChapterActivityRepository,
)

/**
 * The first use of a novel read on its site, the moment the server must know it: its first chapter opened, its add to
 * the library, its rating or its comments, a chapter bookmarked or marked read. The sheet is reported, the page becomes
 * known to the results of Explorer, and the page of the server's novel is made ready so that it opens drawn. A chapter
 * opened needs none of that: the reader opens over the page at once, on the text read since the tap.
 */
class SheetFirstUseRepository(
    private val reports: SheetReportRepository,
    private val lookup: SheetLookupRepository,
    private val page: ServerNovelPage,
    private val reading: NovelReadingRepository,
    val shelving: SheetShelving,
) {

    /** What the server knows of the novel at [url] on the source [sourceId], asked now unless asked lately. */
    suspend fun known(sourceId: Long, url: String): KnownNovel? = lookup.lookUpNow(SourcePage(sourceId, url))

    /** Reports [sheet], read on the source [sourceId]. */
    suspend fun report(sourceId: Long, sheet: SourceSheet): SheetReport = reports.submit(sheet).also { report ->
        if (report is SheetReport.Reported) lookup.remember(SourcePage(sourceId, sheet.novel.url), report.sheet)
    }

    /**
     * The id of the [chapter] of the reported [sheet] the reader opens, the text of the chapter [content] read since
     * the tap handed to it, so that the reader asks neither the server's list nor the site again; null when the server
     * gave the chapter no id. The marks of the member on a novel the report created are known: there are none.
     */
    fun openFirst(sheet: ReportedSheet, chapter: SChapter, content: Deferred<String?>?): Long? {
        val chapterId = sheet.chapterIdOf(chapter.url) ?: return null

        if (sheet.created) page.activity.kept.startEmpty(sheet.novelId)

        content?.let {
            page.chapters.expect(chapterId, it) { text ->
                ChapterText(chapterId, sheet.novelId, sheet.numberOf(chapter.url) ?: 0, chapter.name.trim()
                    .take(TITLE_WIDTH), text, editionId = sheet.editionId, address = addressOf(chapter.url))
            }
        }

        return chapterId
    }

    /** Bookmarks the chapter [chapterId] of the reported [sheet], or marks it read. */
    suspend fun mark(sheet: ReportedSheet, chapterId: Long, bookmark: Boolean): ApiResult<*> =
        reading.mark(sheet.novelId, listOf(chapterId), enabled = true, bookmark = bookmark)

    /**
     * Fetches the page of the server's novel [novelId] as its view model reads it, so that it opens drawn and only
     * refreshes; a part that fails leaves the page to load as usual.
     */
    suspend fun prepare(novelId: Long) = coroutineScope {
        val session = page.activity.session()
        val detail = async { page.novels.getNovelDetail(novelId) }
        val chapters = async { page.chapters.getChapters(novelId) }
        val activity = page.activity.forNovel(novelId)

        detail.await()
        chapters.await()

        val shown = NovelReadingShown(activity.progress.orEmpty(), activity.bookmarks.orEmpty(), null, null)

        page.activity.remember(novelId, session, shown)
    }
}
