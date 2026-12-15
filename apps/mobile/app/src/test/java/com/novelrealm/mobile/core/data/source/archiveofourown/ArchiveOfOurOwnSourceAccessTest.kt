package com.novelrealm.mobile.core.data.source.archiveofourown

import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.catalogue.ChapterTextException
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import com.novelrealm.mobile.core.sitenetwork.ratelimit.RateLimit
import com.novelrealm.mobile.core.sitenetwork.sites.SiteRateLimitedException
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.HttpURLConnection.HTTP_MOVED_TEMP
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import java.net.HttpURLConnection.HTTP_OK
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val BASE_URL = "https://archiveofourown.org"
private const val WORK = "/works/7000001"
private const val FIRST_CHAPTER = "$WORK/chapters/7000002"
private const val SECOND_CHAPTER = "$WORK/chapters/7000003"
private const val MEMBERS_ONLY = "/works/7000050"
private const val SIGN_IN = "/users/login"
private const val VIEW_ADULT_COOKIE = "view_adult=true"

/** The page the site shows before a work for adults to a reader who has not said they may see it. */
private const val ADULT_NOTICE = """<html><body><div id="main" class="works-show region"><p class="caution">""" +
    """This work could have adult content. If you continue, you have agreed that you are willing to see such """ +
    """content.</p>""" +
    """<ul class="actions"><li><a href="$WORK?view_adult=true">Proceed</a></li></ul></div></body></html>"""

/** What [LocalSite] answers to one request: a page, or a redirect to [location]; either may set [cookie]. */
private data class LocalAnswer(val body: String = "", val location: String? = null, val cookie: String? = null)

/**
 * archiveofourown.org played by a server on the loopback, where OkHttp follows the redirects, keeps the cookies and
 * runs the rate limit of the source, all of which a stub in place of the network skips. [answer] reads the path and
 * query of a request and the cookies it carries; a request it leaves unanswered gets a 404.
 */
private class LocalSite(private val answer: (path: String, cookies: String) -> LocalAnswer?) : AutoCloseable {

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)

    val baseUrl: String get() = "http://127.0.0.1:${server.address.port}"

    init {
        server.createContext("/") { exchange ->
            try {
                reply(exchange)
            } finally {
                exchange.close()
            }
        }

        server.start()
    }

    private fun reply(exchange: HttpExchange) {
        val path = exchange.requestURI.rawPath + exchange.requestURI.rawQuery?.let { "?$it" }.orEmpty()
        val answer = answer(path, exchange.requestHeaders.getFirst("Cookie").orEmpty())
        val body = answer?.body.orEmpty().toByteArray()
        val code = when {
            answer == null -> HTTP_NOT_FOUND
            answer.location != null -> HTTP_MOVED_TEMP
            else -> HTTP_OK
        }

        answer?.location?.let { exchange.responseHeaders.add("Location", it) }
        answer?.cookie?.let { exchange.responseHeaders.add("Set-Cookie", it) }
        exchange.sendResponseHeaders(code, if (body.isEmpty()) -1 else body.size.toLong())

        if (body.isNotEmpty()) exchange.responseBody.write(body)
    }

    override fun close() = server.stop(0)
}

/** The cookies of the device, which the client of the sites keeps for every source. */
private class KeptCookies : CookieJar {

    private val kept = CopyOnWriteArrayList<Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        kept += cookies
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = kept.filter { it.matches(url) }
}

/**
 * A work for adults of several chapters, as the site serves it: `view_adult=true` sets a cookie and redirects to the
 * first chapter, whose page shows the work to a reader with that cookie and the notice before it to any other.
 */
private fun adultWork() = LocalSite { path, cookies ->
    when {
        path == "$WORK?view_adult=true" -> LocalAnswer(location = FIRST_CHAPTER, cookie = "$VIEW_ADULT_COOKIE; Path=/")
        path == FIRST_CHAPTER && VIEW_ADULT_COOKIE in cookies -> LocalAnswer(recorded("archiveofourown/work.html"))
        path == FIRST_CHAPTER -> LocalAnswer(ADULT_NOTICE)
        else -> null
    }
}

/** What the site lets a guest reach: the works of its members, the works for adults, and the pace it accepts. */
class ArchiveOfOurOwnSourceAccessTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun source(client: OkHttpClient, definition: SiteDefinition) = ArchiveOfOurOwnSource(
        definition,
        client,
        FilterDataCache(File(folder.root, "${definition.key}.json"), CoroutineScope(Job())),
    )

    private fun source(site: SiteStub, definition: SiteDefinition = archiveOfOurOwn()) = source(site.client, definition)

    private fun source(site: LocalSite, cookies: CookieJar = CookieJar.NO_COOKIES) =
        source(OkHttpClient.Builder().cookieJar(cookies).build(), archiveOfOurOwn(baseUrl = site.baseUrl))

    @Test
    fun aWorkWhoseAddressShowsTheSignInOfTheSiteIsLocked() = runTest {
        val login = SiteAnswer(recorded("archiveofourown/login.html"))
        val source = source(SiteStub { request -> login.takeIf { request.url.encodedPath.startsWith(MEMBERS_ONLY) } })

        val details = runCatching { source.getNovelDetails(SNovel(url = MEMBERS_ONLY, title = "")) }.exceptionOrNull()
        val text = runCatching { source.getChapterText(SChapter(url = MEMBERS_ONLY, name = "")) }.exceptionOrNull()

        assertEquals("$BASE_URL$MEMBERS_ONLY?view_adult=true", (details as? ChapterTextException.Locked)?.url)
        assertTrue(text is ChapterTextException.Locked)
    }

    // The site sends a guest who opens a work kept to its members to its sign-in page, whatever that page holds.
    @Test
    fun aWorkThatSendsAGuestToSignInIsLocked() = runTest {
        val signIn = recorded("archiveofourown/login.html").replace("""id="signin"""", "")
        val site = LocalSite { path, _ ->
            when {
                path.startsWith(MEMBERS_ONLY) -> LocalAnswer(location = "$SIGN_IN?restricted=true")
                path.startsWith(SIGN_IN) -> LocalAnswer(signIn)
                else -> null
            }
        }

        site.use {
            val failure = runCatching { source(site).getNovelDetails(SNovel(url = MEMBERS_ONLY, title = "")) }

            assertEquals(
                "${site.baseUrl}$MEMBERS_ONLY?view_adult=true",
                (failure.exceptionOrNull() as? ChapterTextException.Locked)?.url,
            )
        }
    }

    @Test
    fun theDetailsOfAWorkForAdultsComeFromItsFirstChapterWithTheCookieTheSiteSets() = runTest {
        adultWork().use { site ->
            val work = source(site, KeptCookies()).getNovelDetails(SNovel(url = WORK, title = ""))

            assertEquals("Synthetic Work 1", work.title)
            assertEquals("writer1", work.author)
        }
    }

    @Test
    fun theNoticeBeforeAWorkForAdultsLocksItsDetails() = runTest {
        adultWork().use { site ->
            val failure = runCatching { source(site).getNovelDetails(SNovel(url = WORK, title = "")) }

            assertEquals("${site.baseUrl}$WORK", (failure.exceptionOrNull() as? ChapterTextException.Locked)?.url)
        }
    }

    @Test
    fun theNoticeBeforeAWorkForAdultsIsLockedRatherThanAnEmptyChapter() = runTest {
        val failure = runCatching {
            source(SiteStub { SiteAnswer(ADULT_NOTICE) }).getChapterText(SChapter(url = SECOND_CHAPTER, name = ""))
        }.exceptionOrNull()

        assertEquals("$BASE_URL$SECOND_CHAPTER", (failure as? ChapterTextException.Locked)?.url)
    }

    @Test
    fun aPauseAnsweredWithHttp200IsARateLimit() = runTest {
        val failure = runCatching {
            source(SiteStub { SiteAnswer("<html><body>Retry later</body></html>") }).getLatestUpdates(1)
        }.exceptionOrNull()

        assertTrue(failure is SiteRateLimitedException)
    }

    @Test
    fun theSiteGetsOneRequestEveryTwoSeconds() = runTest {
        val search = recorded("archiveofourown/search.html")

        LocalSite { path, _ -> LocalAnswer(search).takeIf { path.startsWith("/works/search") } }.use { site ->
            val source = source(site)
            val started = System.nanoTime()

            repeat(2) { source.getLatestUpdates(1) }

            assertTrue(System.nanoTime() - started >= 2.seconds.inWholeNanoseconds)
        }
    }

    @Test
    fun eachLanguageIsASourceOfItsOwnThatSharesTheBudgetOfTheSite() {
        val english = source(SiteStub { null })
        val french = source(SiteStub { null }, archiveOfOurOwn("fr", "archiveofourown-fr"))

        assertNotEquals(english.id, french.id)
        assertEquals(listOf(RateLimit(1, 2.seconds)), english.hostBudgets)
        assertEquals(english.hostBudgets, french.hostBudgets)
        assertEquals(listOf("archiveofourown.org"), english.hosts)
    }
}
