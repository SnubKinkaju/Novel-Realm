package com.novelrealm.mobile.core.data.source.sheet

import com.novelrealm.mobile.core.data.catalog.RecentEntries
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.catalogue.getChapterListUpdates
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.catalogue.sourceResult
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.online.HttpSource
import com.novelrealm.mobile.core.data.source.registry.SourceRegistry
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/** The novels of the sites whose details and chapters stay in memory, for a page opened again to draw at once. */
private const val REMEMBERED_NOVELS = 8

/** How long the details and chapters a site gave stand in for the site, before a page opened again asks it again. */
private const val SITE_FRESH_MILLIS = 15 * 60_000L

/** What a site gave of a novel, and when. */
private class SiteAnswer<T>(val value: T, val at: Long)

/**
 * A novel read on its site, for the page of a novel the server does not know yet, and the sheet it reports. As Mihon
 * reads a manga from its database once it has loaded it, the details and the chapters a site gave are kept a while, so
 * that the page opened again draws them without asking the site. A source is called on [ioDispatcher]; a read that
 * outlives the page that asked for it runs in [scope].
 */
class SourceNovelRepository(
    private val browse: SourceBrowseRepository,
    private val registry: SourceRegistry,
    private val ioDispatcher: CoroutineDispatcher,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob()),
    private val clock: () -> Long = System::currentTimeMillis,
) {

    private val details = RecentEntries<Pair<Long, String>, SiteAnswer<SNovel>>(REMEMBERED_NOVELS)
    private val chapters = RecentEntries<Pair<Long, String>, SiteAnswer<List<SChapter>>>(REMEMBERED_NOVELS)

    suspend fun source(sourceId: Long): CatalogueSource? = browse.source(sourceId)

    suspend fun details(source: CatalogueSource, novel: SNovel): Result<SNovel> =
        details.answer(source.id to novel.url) { source.getNovelDetails(novel) }

    suspend fun chapters(source: CatalogueSource, novel: SNovel): Result<List<SChapter>> =
        chapters.answer(source.id to novel.url) { source.getChapterList(novel) }

    /**
     * The chapters of [novel] as [chapters] gives them, but drawn as they arrive: each page the site serves gives the
     * chapters so far, then the whole list comes [SiteChapters.complete]. A failure comes last, with what arrived
     * before it; only a whole list is kept, and one kept while fresh comes at once, whole.
     */
    fun chapterUpdates(source: CatalogueSource, novel: SNovel): Flow<SiteChapters> = flow {
        val key = source.id to novel.url
        val kept = chapters.fresh(key)

        if (kept != null) emit(SiteChapters(kept, complete = true)) else emitAll(readChapters(source, novel, key))
    }

    /**
     * Starts reading the text of [chapter] now, as the tap that opens it asks, beside the report of its novel; the read
     * outlives the page, which the page of the server's novel replaces meanwhile. Null when it fails: the reader then
     * reads it as usual, and says why.
     */
    fun readAhead(source: CatalogueSource, chapter: SChapter): Deferred<String?> =
        scope.async(ioDispatcher) { sourceResult { source.getChapterText(chapter) }.getOrNull() }

    /** The sheet of [novel] and its [chapters] on [source]; null for a source no site file of the index built. */
    fun sheet(source: CatalogueSource, novel: SNovel, chapters: List<SChapter>): SourceSheet? =
        registry.siteOf(source.id)?.let { site -> SourceSheet(site.key, site.language, novel, chapters) }

    fun novelUrl(source: CatalogueSource, novel: SNovel): String? = (source as? HttpSource)?.getNovelUrl(novel)

    /** The page of [chapter] on the site of [source], as the WebView opens it. */
    fun chapterUrl(source: CatalogueSource, chapter: SChapter): String? =
        (source as? HttpSource)?.getChapterUrl(chapter)

    // The failure is caught on the side of the site: past flowOn, it would cancel the collector before the chapters
    // that arrived just before it.
    private fun readChapters(source: CatalogueSource, novel: SNovel, key: Pair<Long, String>): Flow<SiteChapters> =
        flow {
            val at = clock()
            var arrived = emptyList<SChapter>()
            var failure: Throwable? = null

            source.getChapterListUpdates(novel)
                .catch { cause ->
                    if (cause is CancellationException) throw cause

                    failure = cause
                }
                .collect { snapshot ->
                    arrived = snapshot
                    emit(SiteChapters(snapshot, complete = false))
                }

            if (failure == null) chapters.put(key, SiteAnswer(arrived, at))

            emit(SiteChapters(arrived, complete = failure == null, failure = failure))
        }.flowOn(ioDispatcher)

    /** What the site gave for [key], while it stands in for the site. */
    private fun <T> RecentEntries<Pair<Long, String>, SiteAnswer<T>>.fresh(key: Pair<Long, String>): T? =
        this[key]?.takeIf { clock() - it.at < SITE_FRESH_MILLIS }?.value

    /** What the site gave for [key] while fresh, else what it gives now, kept when it succeeds. */
    private suspend fun <T> RecentEntries<Pair<Long, String>, SiteAnswer<T>>.answer(
        key: Pair<Long, String>,
        read: suspend () -> T,
    ): Result<T> {
        fresh(key)?.let { return Result.success(it) }

        val at = clock()

        return sourceResult { withContext(ioDispatcher) { read() } }.onSuccess { put(key, SiteAnswer(it, at)) }
    }
}
