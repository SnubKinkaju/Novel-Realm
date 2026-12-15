package com.novelrealm.mobile.core.data.source.sheet

import com.novelrealm.client.model.EditionResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.SNovelUpdate
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val NOVEL_ID = 1L
private const val HOST = "https://alpha.example.org"

private val EDITION = EditionResponse(address = "/novels/a", chapterCount = 2, id = 5, language = "en",
    lastCheckedAt = null, novelId = NOVEL_ID, source = "alpha")

private val NOVEL = novelDetailResponse(NOVEL_ID, "Dune").copy(editions = listOf(EDITION))

private fun chapter(id: Long, address: String?) =
    chapterResponse(id, NOVEL_ID, id.toInt()).copy(editionId = EDITION.id, address = address)

/** A source whose list of chapters is [chapters], whatever the novel, and which keeps the novels it was asked for. */
private class ListedSource(private val chapters: List<SChapter>) : CatalogueSource {
    val asked = mutableListOf<String>()

    override val id = 1L
    override val name = "Alpha"
    override val lang = "en"
    override val supportsLatest = false

    override suspend fun getPopularNovel(page: Int): NovelsPage = error("A sync reads no listing")

    override suspend fun getLatestUpdates(page: Int): NovelsPage = error("A sync reads no listing")

    override suspend fun getSearchNovel(page: Int, query: String, filters: FilterList): NovelsPage =
        error("A sync reads no listing")

    override suspend fun getNovelUpdate(
        novel: SNovel,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SNovelUpdate = SNovelUpdate(novel, this.chapters).also { asked += novel.url }

    override suspend fun getChapterText(chapter: SChapter): String = error("A sync reads no chapter")
}

class SiteChapterSyncTest {

    private val sheets = mutableListOf<SourceSheet>()
    private val reporter = SheetReporter { sheet -> ReportedSheet(NOVEL_ID, EDITION.id).also { sheets += sheet } }

    private fun TestScope.sync(source: CatalogueSource?) =
        SiteChapterSync({ id -> NOVEL.takeIf { id == NOVEL_ID } }, { source }, reporter,
            StandardTestDispatcher(testScheduler))

    @Test
    fun theChaptersTheSiteListsAndTheServerLacksAreReported() = runTest {
        val source = ListedSource(listOf(SChapter("$HOST/c/3", "Three", 3f), SChapter("$HOST/c/2", "Two", 2f),
            SChapter("/c/1", "One", 1f)))

        val added = sync(source).sync(NOVEL_ID, listOf(chapter(10, "/c/1"), chapter(11, "/c/2")))

        assertTrue(added)
        assertEquals(listOf("$HOST/c/3"), sheets.single().chapters.map { it.url })
        assertEquals(SNovel("/novels/a", "Dune"), sheets.single().novel)
        assertEquals("alpha" to "en", sheets.single().siteKey to sheets.single().language)
    }

    @Test
    fun aSiteThatListsNothingNewReportsNothing() = runTest {
        val source = ListedSource(listOf(SChapter("/c/1", "One", 1f)))

        assertFalse(sync(source).sync(NOVEL_ID, listOf(chapter(10, "/c/1"))))
        assertTrue(sheets.isEmpty())
        assertEquals(listOf("/novels/a"), source.asked)
    }

    @Test
    fun anEditionTheServerHoldsNoChapterOfReportsEveryChapterItsSiteLists() = runTest {
        val source = ListedSource(listOf(SChapter("/c/1", "One", 1f), SChapter("/c/2", "Two", 2f)))

        val added = sync(source).sync(NOVEL_ID, emptyList())

        assertTrue(added)
        assertEquals(listOf("/c/1", "/c/2"), sheets.single().chapters.map { it.url })
        assertEquals(listOf("/novels/a"), source.asked)
    }

    @Test
    fun anEditionKnownByTheNumbersOfItsChaptersIsLeftAsItIs() = runTest {
        val source = ListedSource(listOf(SChapter("/c/2", "Two", 2f)))

        assertFalse(sync(source).sync(NOVEL_ID, listOf(chapter(10, "/c/1"), chapter(11, null))))
        assertTrue(source.asked.isEmpty())
        assertTrue(sheets.isEmpty())
    }

    @Test
    fun aSiteTheAppCannotReadOrANovelTheServerLostReportsNothing() = runTest {
        assertFalse(sync(null).sync(NOVEL_ID, listOf(chapter(10, "/c/1"))))
        assertFalse(sync(ListedSource(emptyList())).sync(NOVEL_ID + 1, emptyList()))
        assertTrue(sheets.isEmpty())
    }
}
