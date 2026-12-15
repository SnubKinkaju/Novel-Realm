package com.novelrealm.mobile.core.data.source.readnovelfull

import com.novelrealm.mobile.core.data.source.behaviour.isLocked
import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.recorded
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BASE_URL = "https://novelbin.com"

private fun page(path: String, html: String = recorded("novelbin/$path")): Document =
    Jsoup.parse(html, "$BASE_URL/$path")

/** A chapter archive in the shape of the other sites of the template: plain lists, the oldest chapter first. */
private const val LIST_ARCHIVE = """
    <div class="panel-body"><ul class="list-chapter">
      <li><a href="/plain-novel/chapter-1.html" title="Chapter 1 - Arrival"><span>Chapter 1 - Arrival</span></a></li>
      <li><a href="/plain-novel/chapter-2.html"><span>Ch. 2</span></a></li>
      <li class="vip"><a href="/plain-novel/chapter-3.html" title="Chapter 3"><span>Chapter 3</span></a></li>
    </ul></div>
"""

class ReadNovelFullPagesTest {

    private val pages = ReadNovelFullPages(coverOf = { "$it#shown" }, lockedChapterSelector = null)

    @Test
    fun aListingGivesEachNovelItsRelativeAddressItsTitleAndItsCover() {
        val listing = pages.listing(page("popular.html"))

        assertEquals(20, listing.novels.size)
        assertEquals(
            SNovel(
                url = "/b/the-copper-lantern",
                title = "The Copper Lantern",
                thumbnailUrl = "https://images.novelbin.com/novel_80_113/the-copper-lantern.jpg#shown",
            ),
            listing.novels.first(),
        )

        assertTrue(listing.hasNextPage)
    }

    @Test
    fun theLastPageOfAListingHasNoNextPage() {
        val html = recorded("novelbin/popular.html").replace("""<li class="next ">""", """<li class="next disabled">""")

        assertFalse(pages.listing(page("popular.html", html)).hasNextPage)
    }

    @Test
    fun theRowsOfTheAdvancedSearchFormAreNotNovels() {
        val listing = pages.listing(page("search.html"))

        assertEquals(20, listing.novels.size)
        assertTrue(listing.novels.all { it.url.startsWith("/b/") && it.title.isNotBlank() })
    }

    @Test
    fun thePageOfANovelGivesItsDetails() {
        val novel = pages.details(page("novel.html"), "/b/the-lantern-ledger")

        assertEquals("/b/the-lantern-ledger", novel.url)
        assertEquals("The Lantern Ledger", novel.title)
        assertEquals("Rowan Vale", novel.author)
        assertNull(novel.artist)
        assertEquals(SNovel.Status.COMPLETED, novel.status)
        assertEquals(listOf("The Second Ledger", "灯笼之书"), novel.altTitles)
        assertEquals("https://images.novelbin.com/novel/the-lantern-ledger.jpg#shown", novel.thumbnailUrl)
        assertEquals(2, novel.description?.split("\n\n")?.size)
        assertTrue(novel.description.orEmpty().startsWith("She folded the map twice"))
    }

    @Test
    fun anOngoingNovelOnHiatusOrDroppedHasThatStatus() {
        val statuses = listOf("Ongoing", "On Hiatus", "Dropped").map { status ->
            val html = recorded("novelbin/novel.html").replace(">Completed</a>", ">$status</a>")

            pages.details(page("novel.html", html), "/b/x").status
        }

        assertEquals(listOf(SNovel.Status.ONGOING, SNovel.Status.ON_HIATUS, SNovel.Status.CANCELLED), statuses)
    }

    @Test
    fun aPageWithoutATitleIsAPageTheSourceNoLongerReads() {
        val failure = runCatching { pages.details(page("novel.html", "<html><body></body></html>"), "/b/x") }

        assertTrue(failure.exceptionOrNull() is PageChangedException)
    }

    @Test
    fun thePageOfANovelGivesTheIdTheArchiveTakes() {
        assertEquals("the-lantern-ledger", pages.novelIdOf(page("novel.html")))
        assertNull(pages.novelIdOf(page("popular.html")))
    }

    @Test
    fun theArchiveGivesEveryChapterNewestFirstWithItsNumber() {
        val chapters = pages.chapters(page("chapter-archive.html"), "The Lantern Ledger")

        assertEquals(139, chapters.size)
        assertEquals("/b/the-lantern-ledger/chapter-1355", chapters[1].url)
        assertEquals("Chapter 135.5", chapters[1].name)
        assertEquals(135.5f, chapters[1].chapterNumber)
        assertEquals("Prologue", chapters.last().name)
        assertEquals(-1f, chapters.last().chapterNumber)
    }

    @Test
    fun anArchiveOfPlainListsIsReadAsWellAndItsSoldRowsMarkedLocked() {
        val selling = ReadNovelFullPages(coverOf = { it }, lockedChapterSelector = "li.vip")

        val chapters = selling.chapters(page("ajax/chapter-archive", LIST_ARCHIVE), "Plain Novel")

        assertEquals(
            listOf("/plain-novel/chapter-3.html", "/plain-novel/chapter-2.html", "/plain-novel/chapter-1.html"),
            chapters.map { it.url },
        )

        assertEquals(listOf("Chapter 3", "Ch. 2", "Chapter 1 - Arrival"), chapters.map { it.name })
        assertEquals(listOf(3f, 2f, 1f), chapters.map { it.chapterNumber })
        assertEquals(listOf(true, false, false), chapters.map { it.isLocked })
    }
}
