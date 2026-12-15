package com.novelrealm.mobile.core.data.source.wattpad

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.online.asJsoup
import com.novelrealm.mobile.core.data.source.recorded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PART = "https://www.wattpad.com/500000002"

private fun pageWithNext(href: String) =
    """<html><head><link rel="next" href="$href" /></head><body></body></html>""".asJsoup(PART)

class WattpadPartPagesTest {

    @Test
    fun theCountOfPagesIsThatOfThePartInTheDataThePagePrefetchesNotThatOfItsStory() {
        val prefetched = """<html><body><script>window.prefetched = {"part.500000002.metadata":{"data":""" +
            """{"id":500000002,"dedication":{},"pages":6,"group":{"id":"1","pages":99}}}};</script></body></html>"""
        val other = prefetched.replace("part.500000002.", "part.500000003.")

        assertEquals(6, prefetched.asJsoup(PART).pageCountOf("500000002"))
        assertNull(other.asJsoup(PART).pageCountOf("500000002"))
        assertNull(recorded("wattpad/part-page-1.html").asJsoup(PART).pageCountOf("500000002"))
    }

    @Test
    fun theCountOfPagesIsReadInThePartAloneWhateverFollowsItInThePrefetchedData() {
        val storyFirst = """<html><body><script>window.prefetched = {"part.500000002.metadata":{"data":""" +
            """{"id":500000002,"title":"A {synthetic} \"part\"","story":{"pages":40},"pages":4}},""" +
            """"story.400000001.metadata":{"data":{"pages":12}}};window.other = 1;</script></body></html>"""
        val withoutCount = """<html><body><script>window.prefetched = {"part.500000002.metadata":{"data":""" +
            """{"id":500000002}},"story.400000001.metadata":{"data":{"pages":12}}};</script></body></html>"""

        assertEquals(4, storyFirst.asJsoup(PART).pageCountOf("500000002"))
        assertNull(withoutCount.asJsoup(PART).pageCountOf("500000002"))
    }

    @Test
    fun theAddressOfALaterPageIsThatOfTheSecondWithItsNumber() {
        val second = pageWithNext("https://www.wattpad.com/500000002-synthetic/page/2/").nextPageOf("500000002")

        assertEquals("/500000002-synthetic/page/5/", second?.pageOfPart(5)?.encodedPath)
    }

    @Test
    fun theNextPageIsTheOneOfTheSamePartOnTheSameHost() {
        val first = recorded("wattpad/part-page-1.html").asJsoup(PART).nextPageOf("500000002")
        val last = recorded("wattpad/part-page-2.html").asJsoup(PART).nextPageOf("500000002")

        assertEquals("/500000002-synthetic-story-one-synthetic-part-2/page/2", first?.encodedPath)
        assertNull(last)
    }

    @Test
    fun aLinkToTheNextPartEndsThePartAndOneWithATrailingSlashIsStillAPage() {
        val nextPart = pageWithNext("https://www.wattpad.com/500000003-the-next-part")
        val slashed = pageWithNext("https://www.wattpad.com/500000002-synthetic/page/2/")

        assertNull(nextPart.nextPageOf("500000002"))
        assertEquals("/500000002-synthetic/page/2/", slashed.nextPageOf("500000002")?.encodedPath)
    }

    @Test
    fun aLinkToAnotherHostOrToAnotherPageOfThePartFailsAsAChangedPage() {
        val links = listOf(
            "https://example.org/500000002-synthetic/page/2",
            "https://www.wattpad.com/500000002-synthetic/comments",
            "https://www.wattpad.com/500000002-synthetic?page=2",
            "https://www.wattpad.com/user/synthetic_writer_1",
        )

        val failures = links.map { runCatching { pageWithNext(it).nextPageOf("500000002") }.exceptionOrNull() }

        assertEquals(List(links.size) { "next page of the part" }, failures.map { (it as? PageChangedException)?.what })
    }

    @Test
    fun aPartIsKnownByItsIdWithOrWithoutTheSlugOfItsTitle() {
        assertEquals("500000002", partIdOf("/500000002"))
        assertEquals("500000002", partIdOf("/500000002-synthetic-story-one-synthetic-part-2"))
        assertEquals("500000002", partIdIn("/500000002-synthetic/page/2"))
        assertEquals("400000001", storyIdOf("/story/400000001-synthetic-story-one"))
        assertNull(storyIdOf("/500000002-synthetic"))
        assertNull(partIdIn("/story/400000001"))
        assertNull(partIdIn("/user/synthetic_writer_1"))
    }

    @Test
    fun thePageOfAPartNamesItsStoryInItsLinkToTheAppOfTheSite() {
        val page = recorded("wattpad/part-page-2.html").asJsoup(PART)

        assertEquals("400000001", page.storyIdOfPart("500000002"))
        assertNull(page.storyIdOfPart("500000003"))
        assertNull(pageWithNext("$PART-synthetic/page/2").storyIdOfPart("500000002"))
    }

    @Test
    fun onlyThePageOfAPartSoldForCoinsShowsItsPaywall() {
        assertTrue(recorded("wattpad/part-locked.html").asJsoup(PART).isPaywalled())
        assertFalse(recorded("wattpad/part.html").asJsoup(PART).isPaywalled())
    }
}
