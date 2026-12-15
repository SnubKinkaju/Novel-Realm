package com.novelrealm.mobile.core.data.source.http

import com.novelrealm.mobile.core.data.source.CachingSite
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.Headers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val LISTING = "/listing"

class SiteFetchesTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Volatile private var body = ""

    private val site by lazy { CachingSite(folder.newFolder("cache")).also { it.answer = { body } } }

    private suspend fun read(): String =
        site.client.get(site.baseUrl + LISTING, Headers.headersOf()).use { it.body.string() }

    @After
    fun stop() = site.close()

    @Test
    fun anAnswerThatHeldSomethingStaysInTheCache() = runTest {
        body = "novels"

        val found = uncachedUnlessKept(site.client.cache, String::isNotEmpty) { read() }

        read()

        assertEquals("novels", found)
        assertEquals(1, site.hits(LISTING))
    }

    @Test
    fun anEmptyAnswerLeavesTheCacheSoTheRetryAsksTheSiteAgain() = runTest {
        val found = uncachedUnlessKept(site.client.cache, String::isNotEmpty) { read() }

        body = "novels"

        assertEquals("", found)
        assertEquals("novels", read())
        assertEquals(2, site.hits(LISTING))
    }

    @Test
    fun anAnswerThatFailedToReadLeavesTheCacheAndTheFailureGoesOn() = runTest {
        body = "markup the source no longer reads"

        val failure = runCatching {
            uncachedUnlessKept(site.client.cache, { _: String -> true }) {
                read().also { throw IOException("unreadable") }
            }
        }.exceptionOrNull()

        read()

        assertTrue(failure is IOException)
        assertEquals(2, site.hits(LISTING))
    }
}
