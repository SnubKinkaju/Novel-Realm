package com.novelrealm.mobile.feature.library.tabs

import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.core.data.library.shelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val DUNE = followedNovel(id = 1, title = "Dune")
private val SOLARIS = followedNovel(id = 2, title = "Solaris")
private val UBIK = followedNovel(id = 3, title = "Ubik")
private val SCIENCE_FICTION = shelf(id = 10, name = "SF", novels = listOf(DUNE, UBIK, DUNE))

private val ENTRIES = listOf(
    libraryEntry(DUNE, status = ReadingStatus.READING),
    libraryEntry(SOLARIS, status = ReadingStatus.COMPLETED),
    libraryEntry(UBIK, status = ReadingStatus.COMPLETED),
)

private val SHELVES = listOf(SCIENCE_FICTION)

class LibraryTabsTest {

    @Test
    fun theTabsAreEveryFollowedNovelThenEachShelfOnce() {
        val tabs = libraryTabs(ENTRIES, SHELVES, statusFilter = null)

        assertEquals(listOf("Tous", "SF"), tabs.map { it.label })
        assertEquals(listOf(DUNE, SOLARIS, UBIK), tabs[0].novels)
        assertEquals(listOf(DUNE, UBIK), tabs[1].novels)
        assertEquals(SCIENCE_FICTION, tabs[1].shelf)
    }

    @Test
    fun theStatusFilterAppliesToEveryTab() {
        val tabs = libraryTabs(ENTRIES, SHELVES, statusFilter = ReadingStatus.COMPLETED.value)

        assertEquals(listOf(SOLARIS, UBIK), tabs[0].novels)
        assertEquals(listOf(UBIK), tabs[1].novels)
    }

    @Test
    fun anEmptyFilteredTabSaysItIsFilteredBeforeAnythingElse() {
        val shelf = LibraryTab(label = "SF", novels = emptyList(), shelf = SCIENCE_FICTION)

        val message = emptyTabMessage(shelf, libraryEmpty = true, statusFilter = ReadingStatus.PAUSED.value)

        assertTrue(message.startsWith("Aucun roman en « En pause » ici."))
    }

    @Test
    fun anEmptyTabTellsAnEmptyShelfFromAnEmptyLibrary() {
        val all = LibraryTab(label = "Tous", novels = emptyList())
        val shelf = all.copy(shelf = SCIENCE_FICTION)

        assertTrue(emptyTabMessage(shelf, true, statusFilter = null).startsWith("Cette étagère est vide."))
        assertTrue(emptyTabMessage(all, true, statusFilter = null).startsWith("Ta bibliothèque est vide."))
        assertEquals("Aucun roman ici pour le moment.", emptyTabMessage(all, libraryEmpty = false, statusFilter = null))
    }
}
