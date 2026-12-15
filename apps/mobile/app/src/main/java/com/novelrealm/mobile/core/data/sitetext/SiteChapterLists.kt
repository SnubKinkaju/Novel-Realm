package com.novelrealm.mobile.core.data.sitetext

import com.novelrealm.mobile.core.data.chaptercache.ChapterCache
import com.novelrealm.mobile.core.data.source.catalogue.Source
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The novel [novel] of edition [editionId] on the site its [source] reads. */
class SiteEdition(val editionId: Long, val source: Source, val novel: SNovel)

/**
 * Finds on its site a chapter the server knows by its number alone, as the chapters the server read before the phones
 * did: in the chapter list of the site, kept a day in the [cache]. A list kept from an earlier run that lacks the
 * chapter is read again, once, as a chapter newer than the list is not in it; a list read in this run is not, so that
 * a chapter the site lacks does not read its whole list at each attempt. The last list stays in memory, so that the
 * next chapter of the same edition does not read it from the disk again.
 */
class SiteChapterLists(private val cache: ChapterCache) {

    private class KeptList(val editionId: Long, val chapters: List<SChapter>)

    // One list of an edition read at a time, so that the chapter shown and the next one fetched ahead read it once,
    // while the list of another edition, perhaps of a slower site, reads beside it.
    private val reading = ConcurrentHashMap<Long, Mutex>()

    private val readThisRun: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    @Volatile private var last: KeptList? = null

    /** The chapter of the site numbered [number], or null when the site lists none. */
    suspend fun find(edition: SiteEdition, number: Int): SChapter? =
        reading.computeIfAbsent(edition.editionId) { Mutex() }.withLock {
            val kept = kept(edition.editionId)
            val found = kept?.let { match(it.chapters, number) }

            when {
                found != null -> found
                kept != null && edition.editionId in readThisRun -> null
                else -> match(fetch(edition), number)
            }
        }

    private suspend fun kept(editionId: Long): KeptList? = last?.takeIf { it.editionId == editionId }
        ?: cache.getChapterList(editionId)?.let { KeptList(editionId, it).also { kept -> last = kept } }

    private suspend fun fetch(edition: SiteEdition): List<SChapter> {
        val chapters = edition.source.getChapterList(edition.novel)

        readThisRun += edition.editionId
        last = KeptList(edition.editionId, chapters)
        cache.putChapterList(edition.editionId, chapters)

        return chapters
    }
}

/**
 * The chapter numbered [number] in [chapters]: the server keeps the whole numbers of the chapters, which a source
 * gives as decimals, -1 when it reads none.
 */
internal fun match(chapters: List<SChapter>, number: Int): SChapter? =
    chapters.firstOrNull { it.chapterNumber == number.toFloat() }
