package com.novelrealm.mobile.ui.library

import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.library.LibraryEntryDto
import com.novelrealm.mobile.ui.novel.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val DUNE = NovelDto(id = 1, title = "Dune")
private val SOLARIS = NovelDto(id = 2, title = "Solaris")
private val UBIK = NovelDto(id = 3, title = "Ubik")
private val SCIENCE_FICTION = CategoryDto(id = 10, name = "SF", novels = listOf(DUNE, UBIK, DUNE))

private val LIBRARY = LibraryUiState(
    entries = listOf(
        LibraryEntryDto(DUNE, status = ReadingStatus.READING.id),
        LibraryEntryDto(SOLARIS, status = ReadingStatus.COMPLETED.id),
        LibraryEntryDto(UBIK, status = ReadingStatus.COMPLETED.id),
    ),
    categories = listOf(SCIENCE_FICTION),
)

class LibraryTabsTest {

    @Test
    fun theTabsAreEveryFollowedNovelThenEachShelfOnce() {
        val tabs = libraryTabs(LIBRARY, statusFilter = null)

        assertEquals(listOf("Tous", "SF"), tabs.map { it.label })
        assertEquals(listOf(DUNE, SOLARIS, UBIK), tabs[0].novels)
        assertEquals(listOf(DUNE, UBIK), tabs[1].novels)
        assertEquals(SCIENCE_FICTION, tabs[1].shelf)
    }

    @Test
    fun theStatusFilterAppliesToEveryTab() {
        val tabs = libraryTabs(LIBRARY, statusFilter = ReadingStatus.COMPLETED.id)

        assertEquals(listOf(SOLARIS, UBIK), tabs[0].novels)
        assertEquals(listOf(UBIK), tabs[1].novels)
    }

    @Test
    fun anEmptyFilteredTabSaysItIsFilteredBeforeAnythingElse() {
        val shelf = LibraryTab(label = "SF", novels = emptyList(), shelf = SCIENCE_FICTION)

        val message = emptyTabMessage(shelf, libraryEmpty = true, statusFilter = ReadingStatus.PAUSED.id)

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
