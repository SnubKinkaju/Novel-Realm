package com.novelrealm.mobile.core.data.migration.search

import com.novelrealm.mobile.core.data.source.novel.SNovel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val TITLE = "I Shall Seal the Heavens"

class SmartSearchEngineTest {

    private val asked = mutableListOf<String>()

    private fun answering(vararg answers: Pair<String, List<SNovel>>): SearchAction {
        val byQuery = answers.toMap()

        return { query ->
            synchronized(asked) { asked += query }
            byQuery[query].orEmpty()
        }
    }

    private fun TestScope.engine(extraQuery: String? = null) =
        SmartSearchEngine(extraQuery, StandardTestDispatcher(testScheduler))

    @Test
    fun aDeepTitleLosesWhatBracketsHoldItsSignsAndItsCase() {
        assertEquals("the hero returns", cleanDeepSearchTitle("The Hero: Returns! (Web Novel) [Official]"))
        assertEquals("tome", removeTextInBrackets("tome (vol. 2)", readForward = true).trim())
    }

    @Test
    fun aTitleInAnotherScriptKeepsItsLetters() {
        assertEquals("我欲封天", cleanDeepSearchTitle("我欲封天"))
        assertEquals("issth", cleanDeepSearchTitle("ISSTH"))
    }

    @Test
    fun theDeepQueriesAreTheTitleItsLongestWordsAndItsFirstWords() {
        assertEquals(listOf("i shall seal the heavens", "heavens shall", "heavens", "i shall", "i"),
            deepSearchQueries("i shall seal the heavens"))
    }

    @Test
    fun theRegularSearchTakesTheClosestTitleOfAnyQuery() = runTest {
        val search = answering(TITLE to listOf(SNovel("/a", "Cooking at Home"), SNovel("/b", "Seal the Heavens")),
            "ISSTH" to listOf(SNovel("/c", "I Shall Seal the Heavens")))

        val found = engine().regularSearch(search, listOf(TITLE, "ISSTH"))

        assertEquals("/c", found?.url)
        assertEquals(setOf(TITLE, "ISSTH"), asked.toSet())
    }

    @Test
    fun noTitleCloseEnoughFindsNothing() = runTest {
        val search = answering(TITLE to listOf(SNovel("/a", "Cooking at Home"), SNovel("/b", "Gardening")))

        assertNull(engine().regularSearch(search, listOf(TITLE)))
    }

    @Test
    fun theOnlyResultOfTheOnlyQueryIsTaken() = runTest {
        val search = answering(TITLE to listOf(SNovel("/a", "Another Name Entirely")))

        assertEquals("/a", engine().regularSearch(search, listOf(TITLE))?.url)
    }

    @Test
    fun theAddedWordsFollowEveryQuery() = runTest {
        val search = answering("$TITLE webnovel" to listOf(SNovel("/a", TITLE)))

        val found = engine("webnovel").regularSearch(search, listOf(TITLE))

        assertEquals("/a", found?.url)
        assertEquals(listOf("$TITLE webnovel"), asked)
    }

    @Test
    fun theDeepSearchAsksTheWordsOfTheTitleThenTheAlternativeTitles() = runTest {
        val search = answering("heavens" to listOf(SNovel("/a", "I Shall Seal the Heavens (Official)"),
            SNovel("/b", "Heavens Above")))

        val found = engine().deepSearch(search, listOf(TITLE, "我欲封天"))

        assertEquals("/a", found?.url)
        assertEquals(setOf("i shall seal the heavens", "heavens shall", "heavens", "i shall", "i", "我欲封天"),
            asked.toSet())
    }
}
