package com.novelrealm.mobile.core.data.source.royalroad

import com.novelrealm.mobile.core.data.source.behaviour.isLocked
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.novel.EMPTY_MEMO
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import java.util.Collections
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document

/** How long the page of a fiction answers the calls that ask for it again, as its chapters asked after its details. */
private val PAGE_KEPT_FOR = 10.seconds

/** How long the chapter list of a fiction tells which of its chapters are open and where their pages are. */
private val LIST_KEPT_FOR = 15.minutes

/** The fictions whose address with the slug stays in memory, and those whose last page does, the latest used. */
private const val KEPT_ADDRESSES = 500
private const val KEPT_PAGES = 8

private const val LOAD_FACTOR = 0.75f

/** The locks the pages of the fictions share, each fiction always under the same one. */
private const val LOCKS = 16

/** The key of the memo of a fiction or a chapter that keeps the address of its page, with the slugs of the titles. */
private const val PAGE = "page"

/** The address of a fiction with the slug of its title, `/fiction/21220/mother-of-learning`, before what follows. */
private val FICTION_ADDRESS = Regex("""^/fiction/\d+/(?!chapter(?:/|$))[^/]+""")

/** The short link of a chapter, `/fiction/chapter/1269041`, which the site redirects to the chapter in its fiction. */
private val SHORT_CHAPTER_LINK = Regex("""^/fiction/chapter/\d+/?$""")

/** What one page of a fiction gave: its details and its chapters, or why each could not be read from it. */
internal class FictionPage(val details: Result<SNovel>, val chapters: Result<List<SChapter>>)

/**
 * What the source keeps in memory of the fictions it read, so that it asks the site no more than it needs. The address
 * of a fiction with the slug of its title, from a card or a page, spares the redirect of its bare address. The page
 * read in the last seconds answers the calls that follow it, so that the details and the chapters of a fiction asked
 * one after the other, as the page of a novel does, cost one request. The chapter list of the last minutes tells which
 * chapters the site locks, which only the list says, and where the pages of the others are. [fetch] reads the page of
 * the site at a path, and [clock] gives the time in milliseconds.
 */
internal class RoyalRoadFictions(private val fetch: suspend (String) -> Document, private val clock: () -> Long) {

    private class Kept(val page: FictionPage, val at: Long)

    private val addresses = lru<String, String>(KEPT_ADDRESSES)
    private val pages = lru<String, Kept>(KEPT_PAGES)

    // A call for the page of a fiction being read waits for it rather than asking the site again.
    private val reading = Array(LOCKS) { Mutex() }

    /** Keeps the addresses of the fictions of [novels], the cards of a list. */
    fun learn(novels: List<SNovel>) = novels.forEach { novel -> novel.pageAddress?.let { addresses[novel.url] = it } }

    /**
     * The page of [fiction], `/fiction/21220`, unless it was read in the last seconds: read at the address the site
     * gave last for it, else at [address], else at its bare address, which the site redirects.
     */
    suspend fun page(fiction: String, address: String? = null): FictionPage =
        reading[Math.floorMod(fiction.hashCode(), LOCKS)].withLock {
            pages[fiction]?.takeIf { isFresh(it, PAGE_KEPT_FOR) }?.page ?: read(fiction, address)
        }

    /**
     * [chapter] as the list of its fiction gives it, null when the list lacks it: from the list kept when it gives the
     * chapter open, otherwise from the list read again, so that a chapter locked or published since is told right. A
     * page whose list the site changed gives none, and the chapter is read at its address.
     */
    suspend fun listed(chapter: SChapter): SChapter? {
        val fiction = fictionPathOf(chapter.url) ?: return null
        val kept = pages[fiction]?.takeIf { isFresh(it, LIST_KEPT_FOR) }?.page?.chapterAt(chapter.url)

        return if (kept != null && !kept.isLocked) kept else page(fiction).chapterAt(chapter.url)
    }

    /** The fiction the short link of a chapter at [path] leads to, read from the page of that chapter. */
    suspend fun fictionOfChapter(path: String): String {
        val document = fetch(path)
        val address = addressOf(document)
        val fiction = fictionPathOf(address)
            ?: throw PageChangedException(document.location(), "fiction of the chapter")

        keep(fiction, fictionAddressOf(address))

        return fiction
    }

    private suspend fun read(fiction: String, address: String?): FictionPage {
        val document = fetch(addresses[fiction] ?: address ?: fiction)
        val page = FictionPage(parsed { detailsOf(document, fiction) }, parsed { chaptersOf(document, fiction) })

        keep(fiction, fictionAddressOf(addressOf(document)))
        pages[fiction] = Kept(page, clock())

        return page
    }

    private fun keep(fiction: String, address: String?) {
        address?.takeIf { fictionPathOf(it) == fiction }?.let { addresses[fiction] = it }
    }

    private fun isFresh(kept: Kept, keptFor: Duration): Boolean = clock() - kept.at < keptFor.inWholeMilliseconds
}

/** The address of the fiction with the slug of its title in [path], an address of the fiction or of a chapter. */
internal fun fictionAddressOf(path: String): String? = FICTION_ADDRESS.find(path)?.value

/** Whether [path] is the short link of a chapter, which names no fiction. */
internal fun isShortChapterLink(path: String): Boolean = SHORT_CHAPTER_LINK.matches(path)

/** The path [document] is the page of: its canonical address, or where the redirects led. */
internal fun addressOf(document: Document): String {
    val canonical = document.selectFirst("link[rel=canonical]")?.absUrl("href")?.toHttpUrlOrNull()

    return (canonical ?: document.location().toHttpUrlOrNull())?.encodedPath.orEmpty()
}

/** The memo that keeps [address], the page of a fiction or a chapter with the slugs of the titles. */
internal fun memoOf(address: String?): JsonObject =
    address?.let { JsonObject(mapOf(PAGE to JsonPrimitive(it))) } ?: EMPTY_MEMO

/** The address of the page of this fiction with the slug of its title, which its memo keeps. */
internal val SNovel.pageAddress: String? get() = (memo[PAGE] as? JsonPrimitive)?.contentOrNull

/** The address of the page of this chapter with the slugs of the titles, which its memo keeps. */
internal val SChapter.pageAddress: String? get() = (memo[PAGE] as? JsonPrimitive)?.contentOrNull

private fun FictionPage.chapterAt(url: String): SChapter? = chapters.getOrNull()?.firstOrNull { it.url == url }

private fun <T> parsed(read: () -> T): Result<T> = try {
    Result.success(read())
} catch (changed: PageChangedException) {
    Result.failure(changed)
}

private fun <K : Any, V : Any> lru(capacity: Int): MutableMap<K, V> = Collections.synchronizedMap(
    object : LinkedHashMap<K, V>(capacity, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > capacity
    },
)
