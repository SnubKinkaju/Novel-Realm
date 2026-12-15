package com.novelrealm.mobile.core.data.sitetext

import com.novelrealm.mobile.core.data.source.ListingSource
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.SourceCalls
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val SLOW_LIST_MILLIS = 60_000L

class SiteChapterListsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val site = SiteStub(::recordedChikari)

    // The address of the novel as the server keeps it, the path of its page, which the Chikari source names too.
    private fun TestScope.edition() = SiteEdition(
        CHIKARI_EDITION, chikariSource(site.client, folder.root), SNovel("/novels/$CHIKARI_SLUG", title = ""),
    )

    @Test
    fun aChapterIsTheOneOfTheListWithItsWholeNumber() {
        val chapters = listOf(SChapter("/n/3", "", 3f), SChapter("/n/2.5", "", 2.5f), SChapter("/n/1", "", 1f),
            SChapter("/n/extra", "", -1f))

        assertEquals("/n/1", match(chapters, 1)?.url)
        assertEquals("/n/3", match(chapters, 3)?.url)
        assertNull(match(chapters, 2))
        assertNull(match(emptyList(), 1))
    }

    @Test
    fun theChaptersOfAnEditionReadItsListOnce() = runTest {
        val lists = SiteChapterLists(chapterCache(folder.root))
        val edition = edition()

        assertEquals("/novels/$CHIKARI_SLUG/1", lists.find(edition, 1)?.url)
        assertEquals("/novels/$CHIKARI_SLUG/3", lists.find(edition, 3)?.url)
        assertEquals(listOf(CHIKARI_LIST), site.paths)
    }

    @Test
    fun aChapterTheListOfThisRunLacksDoesNotReadItAgain() = runTest {
        val lists = SiteChapterLists(chapterCache(folder.root))
        val edition = edition()

        assertNull(lists.find(edition, 2))
        assertNull(lists.find(edition, 2))
        assertEquals(listOf(CHIKARI_LIST), site.paths)
    }

    @Test
    fun theListKeptByAnEarlierRunFindsItsChaptersWithoutTheSite() = runTest {
        SiteChapterLists(chapterCache(folder.root)).find(edition(), 1)

        val found = SiteChapterLists(chapterCache(folder.root)).find(edition(), 3)

        assertEquals("/novels/$CHIKARI_SLUG/3", found?.url)
        assertEquals(listOf(CHIKARI_LIST), site.paths)
    }

    @Test
    fun aListKeptByAnEarlierRunThatLacksTheChapterIsReadAgainOnce() = runTest {
        chapterCache(folder.root).putChapterList(CHIKARI_EDITION, listOf(SChapter("/novels/$CHIKARI_SLUG/1", "", 1f)))

        val lists = SiteChapterLists(chapterCache(folder.root))

        assertEquals("/novels/$CHIKARI_SLUG/3", lists.find(edition(), 3)?.url)
        assertNull(lists.find(edition(), 2))
        assertEquals(listOf(CHIKARI_LIST), site.paths)
        assertEquals(3, chapterCache(folder.root).getChapterList(CHIKARI_EDITION)?.size)
    }

    @Test
    fun aSlowListOfOneEditionDoesNotHoldTheChaptersOfAnother() = runTest {
        val lists = SiteChapterLists(chapterCache(folder.root))
        val calls = SourceCalls()
        val slow = SiteEdition(1, ListingSource("Slow", listOf(SChapter("/slow/1", "", 1f)), calls, SLOW_LIST_MILLIS),
            SNovel("/slow", title = ""))
        val quick = SiteEdition(2, ListingSource("Quick", listOf(SChapter("/quick/1", "", 1f)), calls),
            SNovel("/quick", title = ""))

        val waiting = async { lists.find(slow, 1) }

        runCurrent()

        assertEquals("/quick/1", lists.find(quick, 1)?.url)
        assertEquals(0L, currentTime)
        assertEquals("/slow/1", waiting.await()?.url)
    }

    @Test
    fun twoChaptersOfOneEditionAskedAtOnceReadItsListOnce() = runTest {
        val lists = SiteChapterLists(chapterCache(folder.root))
        val calls = SourceCalls()
        val chapters = listOf(SChapter("/n/2", "", 2f), SChapter("/n/1", "", 1f))
        val source = ListingSource("Alpha", chapters, calls, SLOW_LIST_MILLIS)
        val edition = SiteEdition(1, source, SNovel("/n", title = ""))

        val first = async { lists.find(edition, 1) }
        val second = async { lists.find(edition, 2) }

        assertEquals("/n/1", first.await()?.url)
        assertEquals("/n/2", second.await()?.url)
        assertEquals(listOf("/n"), calls.asked)
    }
}
