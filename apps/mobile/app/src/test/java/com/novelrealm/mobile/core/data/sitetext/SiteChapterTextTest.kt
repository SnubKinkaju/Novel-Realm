package com.novelrealm.mobile.core.data.sitetext

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.chaptertext.SiteFailure
import com.novelrealm.mobile.core.data.chaptertext.siteFailure
import com.novelrealm.mobile.core.data.chaptertext.siteUrl
import com.novelrealm.mobile.core.data.source.ListingSource
import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SourceCalls
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.catalogue.Source
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isConnectionFailure
import java.io.IOException
import java.time.DateTimeException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val NOVEL = 3L
private const val CHAPTER = 12L
private const val UNAVAILABLE = 503

class SiteChapterTextTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val site = SiteStub(::recordedChikari)

    private fun TestScope.texts(stub: SiteStub = site, available: Boolean = true): SiteChapterText {
        val source: Source? = chikariSource(stub.client, folder.root).takeIf { available }
        val lookup = SiteLookup({ novelId -> listOf(chikariEdition(novelId)) }, { source })

        val lists = SiteChapterLists(chapterCache(folder.root))

        return SiteChapterText(lookup, lists, StandardTestDispatcher(testScheduler))
    }

    private fun chapter(number: Int, address: String? = null): ChapterResponse =
        chapterResponse(CHAPTER, NOVEL, number, "Chapter $number").copy(editionId = CHIKARI_EDITION, address = address)

    private suspend fun SiteChapterText.read(chapter: ChapterResponse) = text(checkNotNull(siteOf(chapter)), chapter)

    @Test
    fun aChapterWithAnAddressIsReadThereAsTheSiteServesIt() = runTest {
        val read = texts().read(chapter(1, "/novels/$CHIKARI_SLUG/1"))

        assertEquals(chikariFirstChapter(), (read as ApiResult.Success).data.content)
        assertEquals(CHIKARI_EDITION, read.data.editionId)
        assertEquals(listOf(CHIKARI_READ), site.paths)
    }

    @Test
    fun aChapterKnownByItsNumberAloneIsReadWhereTheListOfItsSitePutsThatNumber() = runTest {
        val read = texts().read(chapter(1))

        assertEquals(chikariFirstChapter(), (read as ApiResult.Success).data.content)
        assertEquals(listOf(CHIKARI_LIST, CHIKARI_READ), site.paths)
    }

    @Test
    fun aLockedChapterSaysSoWithItsPageOnTheSite() = runTest {
        val read = texts().read(chapter(3)) as ApiResult.Error

        assertEquals(SiteFailure.LOCKED, read.siteFailure)
        assertEquals("https://chikari.moe/novels/$CHIKARI_SLUG/3", read.siteUrl)
    }

    @Test
    fun aChapterItsSiteDoesNotListIsNotFound() = runTest {
        val read = texts().read(chapter(7)) as ApiResult.Error

        assertEquals(SiteFailure.NOT_FOUND, read.siteFailure)
        assertFalse(read.isConnectionFailure)
    }

    @Test
    fun aSiteThatFailsIsDownAndALostConnectionStaysOne() = runTest {
        val failing = SiteStub { SiteAnswer("", UNAVAILABLE) }
        val down = texts(failing).read(chapter(1, "/novels/$CHIKARI_SLUG/1")) as ApiResult.Error
        val offline = texts(SiteStub { throw IOException("Connection reset") }).read(chapter(1)) as ApiResult.Error

        assertEquals(SiteFailure.DOWN, down.siteFailure)
        assertTrue(offline.isConnectionFailure)
        assertNull(offline.siteFailure)
    }

    @Test
    fun aSourceThatThrowsWhatNoReaderExpectsFailsTheChapterAsTheSiteDownRatherThanTheApp() = runTest {
        val source = ListingSource("Alpha", emptyList(), SourceCalls())
            .apply { failure = { DateTimeException("Invalid value for MonthOfYear: 25") } }
        val lookup = SiteLookup({ novelId -> listOf(chikariEdition(novelId)) }, { source })
        val texts = SiteChapterText(lookup, SiteChapterLists(chapterCache(folder.root)),
            StandardTestDispatcher(testScheduler))

        val read = texts.read(chapter(1)) as ApiResult.Error

        assertEquals(SiteFailure.DOWN, read.siteFailure)
        assertFalse(read.isConnectionFailure)
    }

    @Test
    fun anEditionOfASiteThisBuildCannotReadHasNoSite() = runTest {
        assertNull(texts(available = false).siteOf(chapter(1)))
        assertNull(texts().siteOf(chapter(1).copy(editionId = NOVEL)))
        assertEquals(emptyList<String>(), site.paths)
    }
}
