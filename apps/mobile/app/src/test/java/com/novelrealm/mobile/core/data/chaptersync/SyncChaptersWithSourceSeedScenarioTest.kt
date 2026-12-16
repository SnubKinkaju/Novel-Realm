package com.novelrealm.mobile.core.data.chaptersync

import com.novelrealm.mobile.core.data.source.PagedSource
import com.novelrealm.mobile.core.data.source.siteChapters
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.FAVORITE_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first complete list of a novel is its back catalogue, however many rows a pull or the server stored before it:
 * nothing of it is news, and its chapters are dated before the novel joined the library.
 */
class SyncChaptersWithSourceSeedScenarioTest {

    @Test
    fun aNovelPulledWithTenRowsThenListedInFullAnnouncesNothing() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.fixture.novel()

        harness.fixture.chapters(novel.id, 10)

        val announced = harness.list(novel, PagedSource(listOf(siteChapters(1..30))))
        val stored = harness.novels.getNovelById(novel.id)
        val added = harness.rows(novel.id).filterKeys { it.removePrefix("/chapter/").toInt() > 10 }.values

        assertEquals(emptyList<Any>(), announced)
        assertEquals(20, added.size)
        assertTrue(added.all { it.state_date_fetch < FAVORITE_TIME })
        assertEquals(FLOW_START, stored.chapterListCompleteAt)
    }

    @Test
    fun aBackCatalogueOfSixtyPagesAnnouncesNothingAndKeepsItsOrder() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.fixture.novel()
        val list = siteChapters(1..600)

        val announced = harness.list(novel, PagedSource(list.chunked(10)))
        val rows = harness.rows(novel.id)
        val dates = list.map { rows.getValue(it.url).state_date_fetch }

        assertEquals(emptyList<Any>(), announced)
        assertTrue(dates.all { it < FAVORITE_TIME })
        assertEquals(dates.sortedDescending(), dates)
        assertEquals(dates.size, dates.toSet().size)
    }

    @Test
    fun theListAfterTheSeedAnnouncesWhatIsNew() = runTest {
        val harness = ChapterSyncHarness(DatabaseFixture.open())
        val novel = harness.fixture.novel()

        harness.list(novel, PagedSource(listOf(siteChapters(1..5))))

        val announced = harness.list(harness.novels.getNovelById(novel.id), PagedSource(listOf(siteChapters(1..6))))

        assertEquals(listOf("/chapter/6"), announced.map { it.url })
    }
}
