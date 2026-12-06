package com.novelrealm.mobile.feature.library.selection

import androidx.compose.ui.state.ToggleableState
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.mobile.core.data.library.followedNovel
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySelectionGateTest {
    private val item = LibraryItemResponse("date", listOf(5), "version", followedNovel(1), 0, ReadingStatus.PAUSED, 2)
    private val selection = listOf(item, item.copy(categoryIds = listOf(5, 6), novel = followedNovel(2)))

    @Test
    fun shelfCountsUseTheFrenchSingularUpToOne() {
        assertEquals("0 roman", novelCount(0))
        assertEquals("1 roman", novelCount(1))
        assertEquals("3 romans", novelCount(3))
    }

    @Test
    fun untouchedShelvesReflectAllNoneAndMixedMemberships() {
        assertEquals(ToggleableState.On, selectionState(selection, 5, null))
        assertEquals(ToggleableState.Off, selectionState(selection, 8, null))
        assertEquals(ToggleableState.Indeterminate, selectionState(selection, 6, null))
    }

    @Test
    fun anExplicitChoiceReplacesAMixedState() {
        assertEquals(ToggleableState.On, selectionState(selection, 6, true))
        assertEquals(ToggleableState.Off, selectionState(selection, 6, false))
    }

    @Test
    fun cyclingAMixedShelfRestoresTheUntouchedDraft() {
        val original = ShelfDraft(emptyList(), emptyList())
        val added = original.toggle(6, selection)
        val removed = added.toggle(6, selection)

        assertEquals(listOf(6L), added.present)
        assertEquals(listOf(6L), removed.absent)
        assertEquals(original, removed.toggle(6, selection))
        assertEquals(original, original.toggle(5, selection).toggle(5, selection))
    }

    @Test
    fun undoUsesReturnedVersionsAndSkipsNovelsWhoseFilingWasAlreadyCorrect() {
        val after = selection.map { it.copy(categoryIds = listOf(5, 6), membershipVersion = "updated") }
        val targets = selection.map { SelectedEntryRequest(it.membershipVersion, it.novel.id) }
        val change = LibrarySelectionAction.File(targets, listOf(6), emptyList())
        val inverse = filingUndo(selection, after, change).single()

        assertEquals(1L, inverse.target.novelId)
        assertEquals("updated", inverse.target.membershipVersion)
        assertEquals(listOf(6L), inverse.absent)
        assertEquals(emptyList<Long>(), inverse.present)

        val concurrent = after.map { it.copy(categoryIds = it.categoryIds + 9L) }
        assertEquals(emptyList<FilingUndo>(), filingUndo(selection, concurrent, change))
    }
}
