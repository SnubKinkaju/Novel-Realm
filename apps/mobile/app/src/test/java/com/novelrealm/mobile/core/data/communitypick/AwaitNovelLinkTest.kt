package com.novelrealm.mobile.core.data.communitypick

import com.novelrealm.mobile.core.database.DatabaseFixture
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AwaitNovelLinkTest {

    /** What the community action asked of the sync and of the link lane, in order. */
    private val steps = mutableListOf<String>()

    private fun links(fixture: DatabaseFixture, onLink: suspend (Long) -> Unit = {}) =
        AwaitNovelLink(CommunityPickRepository(fixture.handler), { novelId ->
            steps += "link"
            onLink(novelId)
        }, { steps += "flush" }, budget = 1.seconds)

    @Test
    fun aLinkedNovelAndChapterGiveTheirIdsOnceTheSyncWasFlushed() = runTest {
        val fixture = DatabaseFixture.open()
        val tides = fixture.readNovel("Les Marées", 3, read = 2)
        fixture.linkNovel(tides.novel.id, 7, 70)
        fixture.linkChapter(tides.chapter(2).id, 702)

        val link = links(fixture).await(tides.novel.id, tides.chapter(2).id)

        assertEquals(LinkedBook(7, 70, 702), link)
        assertEquals(listOf("flush"), steps)
    }

    @Test
    fun aNovelTheServerDoesNotKnowIsLinkedAtOnceAfterTheFlush() = runTest {
        val fixture = DatabaseFixture.open()
        val tides = fixture.readNovel("Les Marées", 3, read = 2)

        val link = links(fixture) { novelId ->
            fixture.linkNovel(novelId, 7, 70)
            fixture.linkChapter(tides.chapter(2).id, 702)
        }.await(tides.novel.id, tides.chapter(2).id)

        assertEquals(LinkedBook(7, 70, 702), link)
        assertEquals(listOf("flush", "link"), steps)
    }

    @Test
    fun aChapterTheLinkHasNotNamedYetKeepsTheActionWaitingUntilTheBudgetRunsOut() = runTest {
        val fixture = DatabaseFixture.open()
        val tides = fixture.readNovel("Les Marées", 3, read = 2)
        fixture.linkNovel(tides.novel.id, 7, 70)

        val chapter = links(fixture).await(tides.novel.id, tides.chapter(2).id)
        val novel = links(fixture).await(tides.novel.id)

        assertNull(chapter)
        assertEquals(LinkedBook(7, 70), novel)
    }
}
