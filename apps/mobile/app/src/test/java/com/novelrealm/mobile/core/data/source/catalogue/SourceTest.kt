package com.novelrealm.mobile.core.data.source.catalogue

import com.novelrealm.mobile.core.data.source.ListingSource
import com.novelrealm.mobile.core.data.source.SourceCalls
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val NOVEL = SNovel(url = "/novels/lantern", title = "Lantern")

private val CHAPTERS = listOf(
    SChapter("/novels/lantern/2", "Lantern - Chapter 2"),
    SChapter("/novels/lantern/1", "Chapter 1"),
)

class SourceTest {

    @Test
    fun aSiteOfOneAnswerGivesItsWholeListOnceAsTheListOfTheSourceIs() = runTest {
        val source = ListingSource("Lantern", CHAPTERS, SourceCalls())

        val updates = source.getChapterListUpdates(NOVEL).toList()

        assertEquals(listOf(source.getChapterList(NOVEL)), updates)
        assertEquals(listOf("Chapter 2", "Chapter 1"), updates.single().map { it.name })
        assertEquals(listOf(2f, 1f), updates.single().map { it.chapterNumber })
    }

    @Test
    fun thePagesOfASiteGiveTheChaptersSoFarEachOnceWhereItCameFirst() = runTest {
        val third = SChapter("/novels/lantern/3", "Chapter 3")
        val pages = flowOf(listOf(third, CHAPTERS[0]), listOf(CHAPTERS[0]), listOf(CHAPTERS[0], CHAPTERS[1]))
        val source = PagedSource(ListingSource("Lantern", emptyList(), SourceCalls()), pages)

        val updates = source.getChapterListUpdates(NOVEL).toList()

        assertEquals(
            listOf(
                listOf("/novels/lantern/3", "/novels/lantern/2"),
                listOf("/novels/lantern/3", "/novels/lantern/2", "/novels/lantern/1"),
            ),
            updates.map { snapshot -> snapshot.map { it.url } },
        )
    }

    @Test
    fun aSiteThatListsNoChapterFailsAsMihonsSyncRefusesIt() = runTest {
        val source = ListingSource("Lantern", emptyList(), SourceCalls())

        val failure = runCatching { source.getChapterListUpdates(NOVEL).toList() }.exceptionOrNull()

        assertTrue(failure is NoChaptersException)
    }
}

/** [listing], whose chapter list comes in [pages]. */
private class PagedSource(listing: ListingSource, private val pages: Flow<List<SChapter>>) :
    CatalogueSource by listing {

    override fun getChapterPages(novel: SNovel): Flow<List<SChapter>> = pages
}
