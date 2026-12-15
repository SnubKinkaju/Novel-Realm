package com.novelrealm.mobile.core.data.sitetext

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.chaptertext.SiteFailure
import com.novelrealm.mobile.core.data.chaptertext.chapterText
import com.novelrealm.mobile.core.data.chaptertext.siteFailure
import com.novelrealm.mobile.core.data.chaptertext.siteUrl
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isConnectionFailure
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val NOVEL = 3L
private const val CHAPTER = 12L
private const val NOT_FOUND = 404

class SiteFirstChapterTextTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val site = SiteStub(::recordedChikari)
    private val logs = mutableListOf<String>()
    private val asked = mutableListOf<Long>()

    /** The server as it was before the phones read the sites: it holds the text it read on chikari.moe. */
    private var server = ChapterTextSource { id, chapter ->
        asked += id
        ApiResult.Success(chapterText(checkNotNull(chapter), chikariFirstChapter()))
    }

    private fun TestScope.texts(stub: SiteStub = site, available: Boolean = true) = siteFirstTexts(
        chikariSource(stub.client, folder.root).takeIf { available },
        { id, chapter -> server.text(id, chapter) },
        chapterCache(folder.root),
        logs::add,
    )

    private fun String.toByteList() = encodeToByteArray().toList()

    private fun chapter(number: Int): ChapterResponse =
        chapterResponse(CHAPTER, NOVEL, number, "Chapter $number").copy(editionId = CHIKARI_EDITION)

    @Test
    fun theSiteOfTheEditionGivesTheTextTheServerHasByteForByte() = runTest {
        val fromServer = server.text(CHAPTER, chapter(1)) as ApiResult.Success

        asked.clear()

        val fromSite = texts().text(CHAPTER, chapter(1)) as ApiResult.Success

        assertEquals(fromServer.data.content.toByteList(), fromSite.data.content.toByteList())
        assertEquals(emptyList<Long>(), asked)
        assertEquals(listOf("Chapter $CHAPTER read from Chikari"), logs)
    }

    @Test
    fun aTextReadOnceIsReadAgainFromTheCacheWithoutTheSite() = runTest {
        texts().text(CHAPTER, chapter(1))

        val again = texts().text(CHAPTER, chapter(1)) as ApiResult.Success

        assertEquals(chikariFirstChapter(), again.data.content)
        assertEquals(listOf(CHIKARI_LIST, CHIKARI_READ), site.paths)
        assertEquals("Chapter $CHAPTER read from the chapter cache", logs.last())
    }

    @Test
    fun theDeviceKeepsTheTextOfAChapterOnceReadAndNothingBefore() = runTest {
        val before = texts().kept(CHAPTER, chapter(1))
        texts().text(CHAPTER, chapter(1))

        val after = texts().kept(CHAPTER, chapter(1))

        assertEquals(null, before)
        assertEquals(chikariFirstChapter(), after?.content)
        assertEquals(listOf(CHIKARI_LIST, CHIKARI_READ), site.paths)
    }

    @Test
    fun aTextIsGivenBeforeItIsWrittenThenFoundByItsChapterAloneWithoutAList() = runTest {
        val texts = texts()

        texts.text(CHAPTER, chapter(1))

        assertEquals(0, File(folder.root, "chapter-cache/texts").listFiles().orEmpty().size)

        runCurrent()
        asked.clear()

        val again = texts.text(CHAPTER, null) as ApiResult.Success

        assertEquals(chikariFirstChapter(), texts.kept(CHAPTER, null)?.content)
        assertEquals(chikariFirstChapter(), again.data.content)
        assertEquals(emptyList<Long>(), asked)
    }

    @Test
    fun aChapterOfASiteThisBuildCannotReadComesFromTheServer() = runTest {
        val read = texts(available = false).text(CHAPTER, chapter(1))

        assertTrue(read is ApiResult.Success)
        assertEquals(listOf(CHAPTER), asked)
        assertEquals(listOf("Chapter $CHAPTER read from the server: no source reads its edition"), logs)
    }

    @Test
    fun aChapterNoListNamesComesFromTheServer() = runTest {
        server = ChapterTextSource { id, _ ->
            asked += id
            ApiResult.Success(chapterText(chapterResponse(id, NOVEL, 1), "Du serveur"))
        }

        val read = texts().text(CHAPTER, null) as ApiResult.Success

        assertEquals("Du serveur", read.data.content)
        assertEquals(emptyList<String>(), site.paths)
    }

    @Test
    fun theTextOfTheServerStandsInForASiteThatFails() = runTest {
        val read = texts().text(CHAPTER, chapter(3)) as ApiResult.Success

        assertEquals(chikariFirstChapter(), read.data.content)
        assertEquals(listOf(CHAPTER), asked)
        assertTrue(logs.single().startsWith("Chapter $CHAPTER: Chikari failed (SITE_CHAPTER_LOCKED"))
    }

    @Test
    fun whenTheServerHasNoTextEitherTheReaderLearnsWhyTheSiteFailed() = runTest {
        server = ChapterTextSource { _, _ -> ApiResult.Error(NOT_FOUND, "No chapter") }

        val locked = texts().text(CHAPTER, chapter(3)) as ApiResult.Error

        server = ChapterTextSource { _, chapter -> ApiResult.Success(chapterText(checkNotNull(chapter), " \n")) }

        val blank = texts().text(CHAPTER, chapter(3)) as ApiResult.Error

        assertEquals(SiteFailure.LOCKED, locked.siteFailure)
        assertEquals("https://chikari.moe/novels/$CHIKARI_SLUG/3", locked.siteUrl)
        assertEquals(SiteFailure.LOCKED, blank.siteFailure)
    }

    @Test
    fun withoutANetworkTheReaderShowsTheDeviceOffline() = runTest {
        server = ChapterTextSource { _, _ -> ApiResult.Error(null, "Network unreachable") }

        val offline = SiteStub { throw IOException("Connection reset") }

        val read = texts(offline).text(CHAPTER, chapter(1)) as ApiResult.Error

        assertTrue(read.isConnectionFailure)
        assertEquals("Network unreachable", read.message)
    }
}
