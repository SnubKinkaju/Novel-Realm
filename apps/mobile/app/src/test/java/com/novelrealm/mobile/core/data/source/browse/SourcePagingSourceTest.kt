package com.novelrealm.mobile.core.data.source.browse

import androidx.paging.PagingSource
import com.novelrealm.mobile.core.data.source.CachingSite
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.http.get
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.SNovelUpdate
import com.novelrealm.mobile.core.data.source.online.HttpSource
import java.io.IOException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val PAGE_SIZE = 25

private const val POPULAR = "/popular"

private const val UNREADABLE = "markup the source no longer reads"

private fun novel(url: String) = SNovel(url, url.removePrefix("/"))

/** A source whose listings answer [pages] by number, and fail past them as a site offline would. */
private class PagedSource(private val pages: Map<Int, NovelsPage>) : CatalogueSource {
    val requests = mutableListOf<String>()

    override val id = 1L
    override val name = "Paged"
    override val lang = "en"
    override val supportsLatest = true

    override suspend fun getPopularNovel(page: Int) = answer("popular", page)

    override suspend fun getLatestUpdates(page: Int) = answer("latest", page)

    override suspend fun getSearchNovel(page: Int, query: String, filters: FilterList) = answer("search $query", page)

    override suspend fun getNovelUpdate(
        novel: SNovel,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SNovelUpdate = error("A listing reads no novel")

    override suspend fun getChapterText(chapter: SChapter): String = error("A listing reads no chapter")

    private fun answer(listing: String, page: Int): NovelsPage {
        requests += "$listing $page"

        return pages[page] ?: throw IOException("offline")
    }
}

/** A source that lists the addresses its site gives, one a line, through a client with a cache. */
private class CachedListing(private val site: CachingSite) : HttpSource(site.client) {
    override val baseUrl: String get() = site.baseUrl
    override val name = "Cached"
    override val lang = "en"
    override val supportsLatest = false

    override suspend fun getPopularNovel(page: Int): NovelsPage {
        val body = client.get(baseUrl + POPULAR, headers).use { it.body.string() }

        if (body == UNREADABLE) throw IOException("The page changed")

        return NovelsPage(body.lines().filter(String::isNotBlank).map(::novel), hasNextPage = false)
    }

    override suspend fun getLatestUpdates(page: Int): NovelsPage = error("The site has no latest updates")

    override suspend fun getSearchNovel(page: Int, query: String, filters: FilterList): NovelsPage =
        error("The site has no search")

    override suspend fun getNovelUpdate(
        novel: SNovel,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SNovelUpdate = error("A listing reads no novel")

    override suspend fun getChapterText(chapter: SChapter): String = error("A listing reads no chapter")
}

class SourcePagingSourceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.pagingOf(source: CatalogueSource, listing: SourceListing) =
        SourcePagingSource(source, listing, StandardTestDispatcher(testScheduler))

    private suspend fun SourcePagingSource.loadPage(key: Int?) =
        load(PagingSource.LoadParams.Refresh(key, PAGE_SIZE, placeholdersEnabled = false))

    @Test
    fun eachListingAsksItsOwnPagesFromTheFirst() = runTest {
        val source = PagedSource(mapOf(1 to NovelsPage(listOf(novel("/a")), hasNextPage = false)))

        pagingOf(source, SourceListing.Popular).loadPage(null)
        pagingOf(source, SourceListing.Latest).loadPage(null)
        pagingOf(source, SourceListing.Search("sea", FilterList())).loadPage(null)

        assertEquals(listOf("popular 1", "latest 1", "search sea 1"), source.requests)
    }

    @Test
    fun aNovelListedAgainOnALaterPageShowsOnce() = runTest {
        val source = PagedSource(mapOf(
            1 to NovelsPage(listOf(novel("/a"), novel("/b")), hasNextPage = true),
            2 to NovelsPage(listOf(novel("/b"), novel("/c")), hasNextPage = false),
        ))

        val paging = pagingOf(source, SourceListing.Popular)

        val first = paging.loadPage(null) as PagingSource.LoadResult.Page
        val second = paging.loadPage(first.nextKey) as PagingSource.LoadResult.Page

        assertEquals(listOf("/a", "/b"), first.data.map { it.url })
        assertEquals(2, first.nextKey)
        assertEquals(listOf("/c"), second.data.map { it.url })
        assertEquals(null, second.nextKey)
    }

    @Test
    fun anEmptyPageIsNoResultsAndAFailedOneCarriesItsError() = runTest {
        val source = PagedSource(mapOf(1 to NovelsPage(emptyList(), hasNextPage = false)))

        val empty = pagingOf(source, SourceListing.Popular).loadPage(null) as PagingSource.LoadResult.Error
        val failed = pagingOf(source, SourceListing.Popular).loadPage(2) as PagingSource.LoadResult.Error

        assertTrue(empty.throwable is NoResultsException)
        assertTrue(failed.throwable is IOException)
    }

    @Test
    fun aPageThatFailedOrHeldNothingLeavesTheCacheSoTheRetryAsksTheSiteAgain() = runTest {
        val site = CachingSite(folder.newFolder("cache"))
        val answers = mutableListOf(UNREADABLE, "", "/a")
        val source = CachedListing(site).also { site.answer = { answers.first() } }

        val results = site.use {
            List(answers.size) { pagingOf(source, SourceListing.Popular).loadPage(null).also { answers.removeAt(0) } }
        }

        assertTrue((results[0] as PagingSource.LoadResult.Error).throwable is IOException)
        assertTrue((results[1] as PagingSource.LoadResult.Error).throwable is NoResultsException)
        assertEquals(listOf("/a"), (results[2] as PagingSource.LoadResult.Page).data.map { it.url })
        assertEquals(3, site.hits(POPULAR))
    }
}
