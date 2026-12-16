package com.novelrealm.mobile.core.data.source.theme

import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.http.RateLimitInterceptor
import com.novelrealm.mobile.core.data.source.http.rateLimit
import com.novelrealm.mobile.core.data.source.novel.NovelsPage
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.SNovelUpdate
import com.novelrealm.mobile.core.sitenetwork.cloudflare.ChallengeSolver
import com.novelrealm.mobile.core.sitenetwork.cloudflare.CloudflareInterceptor
import com.novelrealm.mobile.core.sitenetwork.ratelimit.HostRateLimits
import com.novelrealm.mobile.core.sitenetwork.ratelimit.RateLimitInterceptor as HostRateLimitInterceptor
import com.novelrealm.mobile.core.sitenetwork.webview.AndroidCookieJar
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val SITE = SiteDefinition(
    schema = 1,
    revision = 1,
    minAppEngine = 1,
    key = "example",
    name = "Example",
    language = "en",
    baseUrl = "https://example.org",
    theme = "madara",
)

private val LATER = Interceptor { it.proceed(it.request()) }

private val OF_THE_SOURCE = Interceptor { it.proceed(it.request()) }

/** Never asked: the tests that use it only read the order of the interceptors. */
private object NoSolver : ChallengeSolver {
    override fun prepare(): Boolean = false

    override fun solve(request: Request, clearance: String?) = Unit
}

/** A source of the example site: its search answers the query it got, its addresses one novel each. */
private class ExampleSource(
    site: SiteDefinition,
    cache: FilterDataCache,
    network: OkHttpClient = OkHttpClient(),
    override val versionId: Int = 1,
) : KeiSource(site, network, cache) {

    override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder =
        rateLimit(2).addInterceptor(OF_THE_SOURCE).addNetworkInterceptor(LATER)

    override suspend fun getPopularNovel(page: Int) = NovelsPage(emptyList(), hasNextPage = false)

    override suspend fun getLatestUpdates(page: Int) = NovelsPage(emptyList(), hasNextPage = false)

    override suspend fun getSearchNovelList(page: Int, query: String, filters: FilterList) =
        NovelsPage(listOf(SNovel(url = "/search", title = query)), hasNextPage = false)

    override suspend fun getNovelByUrl(url: HttpUrl) = SNovel(url = url.encodedPath, title = "Opened")

    override suspend fun getNovelUpdate(
        novel: SNovel,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ) = SNovelUpdate(novel, chapters)

    override suspend fun getChapterText(chapter: SChapter) = ""
}

class KeiSourceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun source(site: SiteDefinition = SITE, network: OkHttpClient = OkHttpClient()) =
        ExampleSource(site, FilterDataCache(File(folder.root, "filters.json"), CoroutineScope(Job())), network)

    @Test
    fun theIdIsMihonsHashOfTheKeyOfTheSiteSoThatARenameKeepsIt() {
        val digest = MessageDigest.getInstance("MD5").digest("example".toByteArray())
        val mihonId = (0..7).map { digest[it].toLong() and 0xff shl 8 * (7 - it) }.reduce(Long::or) and Long.MAX_VALUE

        assertEquals(mihonId, source().id)
        assertEquals(source().id, source(SITE.copy(name = "Example Renamed")).id)
        assertNotEquals(source().id, source(SITE.copy(key = "example-fr", language = "fr")).id)
    }

    @Test
    fun aNewVersionOfTheSourceKeepsItsId() {
        val cache = FilterDataCache(File(folder.root, "filters.json"), CoroutineScope(Job()))

        assertEquals(source().id, ExampleSource(SITE, cache, versionId = 2).id)
    }

    @Test
    fun theSourceIsTheSiteOfItsFile() {
        val source = source()

        assertEquals("Example", source.name)
        assertEquals("en", source.lang)
        assertEquals("https://example.org", source.baseUrl)
        assertEquals("https://example.org/", source.headers["Referer"])
    }

    @Test
    fun aQueryThatIsAnAddressOpensItRatherThanSearching() = runTest {
        val opened = source().getSearchNovel(1, "https://example.org/novel/a-river/", FilterList())
        val searched = source().getSearchNovel(1, "a river", FilterList())

        assertEquals(listOf("/novel/a-river/"), opened.novels.map { it.url })
        assertEquals(listOf("a river"), searched.novels.map { it.title })
    }

    @Test
    fun theRateLimitOfTheSourceIsTheLastNetworkInterceptor() {
        val interceptors = source().client.networkInterceptors

        assertTrue(LATER in interceptors)
        assertTrue(interceptors.last() is RateLimitInterceptor)
    }

    @Test
    fun theInterceptorsOfTheSourceRunBeforeCloudflareThenTheBudgetOfTheHost() {
        val sites = OkHttpClient.Builder()
            .addInterceptor(CloudflareInterceptor(AndroidCookieJar(), NoSolver))
            .addInterceptor(HostRateLimitInterceptor(HostRateLimits { 0L }))
            .build()

        val interceptors = source(network = sites).client.interceptors

        assertTrue(OF_THE_SOURCE in interceptors)
        assertTrue(interceptors[interceptors.size - 2] is CloudflareInterceptor)
        assertTrue(interceptors.last() is HostRateLimitInterceptor)
    }

    @Test
    fun withoutDataToFetchTheFiltersAreThoseOfTheSource() {
        assertEquals(emptyList<Any>(), source().getFilterList().list)
    }
}
