package com.novelrealm.mobile.core.data.migration.search

import com.novelrealm.mobile.core.data.migration.MigrationTestbed
import com.novelrealm.mobile.core.data.source.RECORDED_SLUG
import com.novelrealm.mobile.core.preference.store.plusAssign
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val TITLE = "I Shall Seal the Heavens"

private val NOVEL = MigratedNovel(1, TITLE, "alpha", "/novels/$RECORDED_SLUG")

class CandidateRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private suspend fun TestScope.testbed(added: List<String>? = null): MigrationTestbed {
        val testbed = MigrationTestbed(folder.root, StandardTestDispatcher(testScheduler), backgroundScope)

        if (added == null) testbed.start() else testbed.start(added)
        runCurrent()

        return testbed
    }

    @Test
    fun theTargetsAreTheSourcesAddedInTheEnabledLanguagesEachPinnedOrHidden() = runTest {
        val testbed = testbed(added = listOf("alpha", "beta", "lumiere"))

        testbed.preferences.pinnedSources += testbed.sourceId("Beta").toString()
        testbed.preferences.disabledSources += testbed.sourceId("Alpha").toString()

        val targets = testbed.candidates.targetSources().associate { it.entry.name to (it.entry.pinned to it.hidden) }

        assertEquals(mapOf("Alpha" to (false to true), "Beta" to (true to false)), targets)
    }

    @Test
    fun theTitlesAddTheAlternativeTitlesOfTheSiteEvenWhenItsExtensionIsNotAdded() = runTest {
        val testbed = testbed(added = listOf("beta"))

        val titles = testbed.candidates.titlesOf(NOVEL)

        assertEquals(listOf(TITLE, "Demon Sealer", "ISSTH", "我欲封天"), titles)
        assertEquals("Alpha", testbed.candidates.siteName("alpha"))
    }

    @Test
    fun aSiteNoSourceReadsGivesTheTitleAlone() = runTest {
        val testbed = testbed()

        assertEquals(listOf("Lost"), testbed.candidates.titlesOf(MigratedNovel(1, " Lost ", "nowhere", "/novels/lost")))
        assertEquals("nowhere", testbed.candidates.siteName("nowhere"))
    }

    @Test
    fun anotherSourceFindsTheNovelWithItsDetailsAndItsChapters() = runTest {
        val testbed = testbed()

        val found = testbed.candidates.search(NOVEL, listOf(TITLE), testbed.sourceId("Beta"),
            CandidateSearch(deep = false, extraQuery = null))

        assertEquals("/novels/$RECORDED_SLUG", found?.novel?.url)
        assertEquals("Beta", found?.sourceName)
        assertEquals(listOf("Demon Sealer", "ISSTH", "我欲封天"), found?.novel?.altTitles)
        assertEquals(3L, found?.chapterCount)
        assertEquals(3.0, found?.latestNumber)
    }

    @Test
    fun theVeryEditionMigratedIsNoCandidate() = runTest {
        val testbed = testbed()
        val absolute = NOVEL.copy(address = "https://alpha.example.org/novels/$RECORDED_SLUG")

        val found = testbed.candidates.search(absolute, listOf(TITLE), testbed.sourceId("Alpha"),
            CandidateSearch(deep = true, extraQuery = null))

        assertNull(found)
    }

    @Test
    fun aMatchIsARowOfThePhoneWithItsDetailsAndItsChaptersStored() = runTest {
        val testbed = testbed()

        val found = checkNotNull(testbed.candidates.search(NOVEL, listOf(TITLE), testbed.sourceId("Beta"),
            CandidateSearch(deep = false, extraQuery = null)))
        val stored = testbed.rows.novels.getNovelById(found.novel.id)
        val again = testbed.candidates.searchSource(testbed.sourceId("Beta"), TITLE)

        assertEquals(found.novel.id, stored.id)
        assertEquals(listOf("Demon Sealer", "ISSTH", "我欲封天"), stored.altTitles)
        assertEquals(found.novel.id, again.first { it.url == found.novel.url }.id)
    }
}
