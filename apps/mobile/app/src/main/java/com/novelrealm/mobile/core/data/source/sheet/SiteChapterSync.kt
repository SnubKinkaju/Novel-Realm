package com.novelrealm.mobile.core.data.source.sheet

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.EditionResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.catalogue.sourceResult
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Mihon's refresh of the chapters of a manga from its source, for a novel of the server: the chapters the site of an
 * edition lists and the server lacks are reported, which the server adds within its limits, never removing one. The
 * editions are those whose chapters the list of the server shows; an empty list stands for the edition the server
 * lists a novel by, its first, which then reports every chapter of its site. An edition whose chapters the server read
 * before the phones did, known by their number alone, is left as it is: their addresses are not the site's, and
 * reporting its list would add every chapter again.
 */
class SiteChapterSync(
    private val novelOf: suspend (novelId: Long) -> NovelDetailResponse?,
    private val sourceOfSite: suspend (siteKey: String) -> CatalogueSource?,
    private val reporter: SheetReporter,
    private val ioDispatcher: CoroutineDispatcher,
) {

    /** Reports the chapters of the sites of [novelId] that [known] lacks; true when the server took some. */
    suspend fun sync(novelId: Long, known: List<ChapterResponse>): Boolean {
        val novel = novelOf(novelId) ?: return false
        val listed = known.groupBy { it.editionId }
        val editions = if (known.isEmpty()) novel.editions.take(1) else novel.editions.filter { it.id in listed }
        var added = false

        for (edition in editions) {
            val chapters = listed[edition.id].orEmpty()

            if (chapters.any { it.address == null }) continue

            val missing = missingChapters(edition, chapters.mapNotNullTo(HashSet()) { it.address?.let(::addressOf) })

            if (missing.isNotEmpty()) {
                val sheet = SourceSheet(edition.source, edition.language, SNovel(edition.address, novel.title), missing)

                added = reporter.report(sheet) != null || added
            }
        }

        return added
    }

    private suspend fun missingChapters(edition: EditionResponse, addresses: Set<String>): List<SChapter> {
        val source = sourceOfSite(edition.source) ?: return emptyList()
        val listed = sourceResult {
            withContext(ioDispatcher) { source.getChapterList(SNovel(edition.address, title = "")) }
        }

        return listed.getOrDefault(emptyList()).filter { addressOf(it.url) !in addresses }
    }
}
