package com.novelrealm.mobile.core.data.novelpage

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chaptersync.ChapterSyncInput
import com.novelrealm.mobile.core.data.link.LinkReason
import com.novelrealm.mobile.core.data.link.LinkRepository
import com.novelrealm.mobile.core.data.link.LinkRequests
import com.novelrealm.mobile.core.data.link.NovelLink
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novelchange.RemoteFetch
import com.novelrealm.mobile.core.data.novelsource.NovelSite
import com.novelrealm.mobile.core.data.serverlist.EditionCursor
import com.novelrealm.mobile.core.data.serverlist.LookupEntry
import com.novelrealm.mobile.core.data.serverlist.ServerChapterList
import com.novelrealm.mobile.core.data.serverlist.ServerLookup
import com.novelrealm.mobile.core.data.source.catalogue.Source
import kotlin.coroutines.CoroutineContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The parts of the novel screen's network: the server's lists and lookups, the link lane and who is signed in. */
internal class NovelServer(
    val chapters: ServerChapterList,
    val lookup: ServerLookup,
    val links: LinkRepository,
    val requests: LinkRequests,
    val signedIn: StateFlow<Boolean>,
    val requestSync: () -> Unit = {},
)

/**
 * What the novel screen asks of the network, always in the background, each answer written in the phone's database
 * for the screen's flows to show: the site's details and chapter list, the server's list of an edition, its news
 * after the newest chapter it told of, and its figures. As Mihon's screen model reads the site in withIOContext, the
 * site is read and parsed on [io], whatever the caller's thread.
 */
class NovelRefreshRepository internal constructor(
    private val interactors: NovelInteractors,
    private val server: NovelServer,
    private val clock: Clock = Clock.System,
    private val io: CoroutineContext = Dispatchers.IO,
) {

    val signedIn: Boolean get() = server.signedIn.value

    /** Starts a sync of the member's state, as a pull to refresh asks beside the site's list. */
    fun requestSync() = server.requestSync()

    /** The site's details of [novel], stored, as Mihon's fetch of a manga's details. */
    suspend fun fetchDetails(novel: Novel, source: Source) {
        withContext(io) { interactors.updateNovelFromRemote(RemoteFetch(novel, source, fetchDetails = true)) }
    }

    /** The site's chapter list of [novel], each page written as it comes; returns the chapters to announce. */
    suspend fun fetchChapters(novel: Novel, source: Source, manual: Boolean): List<Chapter> = withContext(io) {
        interactors.syncChaptersWithSource.await(ChapterSyncInput(novel, source, manualFetch = manual))
    }

    /**
     * The server's whole list of [novel]'s edition, as provisional rows the site's list confirms; the edition is
     * looked up first when the phone does not know it. Returns how many chapters the server listed, null when none.
     */
    suspend fun fetchServerList(novel: Novel, site: NovelSite): Int? {
        val link = server.links.getNovelLink(novel.id)
        val editionId = link?.serverEditionId ?: lookUpWhenStale(novel, site, link)?.serverEditionId ?: return null

        return server.chapters.fetch(EditionCursor(novel.id, editionId))
    }

    /** The server's chapters of a linked novel after the newest it told of, within two seconds. */
    suspend fun fetchNews(link: NovelLink?): Int? {
        val editionId = link?.serverEditionId ?: return null
        val cursor = EditionCursor(link.novelId, editionId, link.knownChapterId)

        return withTimeoutOrNull(NEWS_BUDGET) { server.chapters.fetch(cursor, pages = 1) }
    }

    /** The figures and ids of [novel], asked again only when those at hand are an hour old. */
    suspend fun lookUpIfStale(novel: Novel, site: NovelSite) {
        lookUpWhenStale(novel, site, server.links.getNovelLink(novel.id))
    }

    /** Asks the link lane for [novelId]'s ids, the reason telling how soon. */
    suspend fun requestLink(novelId: Long, reason: LinkReason) = server.requests.request(novelId, reason)

    /** Wakes the link lane for the novels already waiting, none of which a member waits on here. */
    suspend fun wakeLinks() = server.requests.wake(expedited = false)

    private suspend fun lookUpWhenStale(novel: Novel, site: NovelSite, link: NovelLink?): NovelLink? {
        val at = link?.figures?.at

        return if (at == null || clock.now() - at >= FIGURES_AGE) lookUp(novel, site) else null
    }

    private suspend fun lookUp(novel: Novel, site: NovelSite): NovelLink? {
        val family = site.stored?.key ?: return null

        server.lookup.lookUp(LookupEntry(novel.id, novel.url, family))

        return server.links.getNovelLink(novel.id)
    }

    private companion object {
        val NEWS_BUDGET = 2.seconds
        val FIGURES_AGE = 1.hours
    }
}
