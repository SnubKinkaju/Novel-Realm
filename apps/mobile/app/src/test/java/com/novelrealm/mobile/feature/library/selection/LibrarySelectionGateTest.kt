package com.novelrealm.mobile.feature.library.selection

import androidx.compose.ui.state.ToggleableState
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfDraft
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.library.shelves.shelfState
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySelectionGateTest {
    private val item = LibraryItemResponse("date", listOf(5), "version", followedNovel(1), 0, ReadingStatus.PAUSED, 2)
    private val selection = listOf(item, item.copy(categoryIds = listOf(5, 6), novel = followedNovel(2)))

    @Test
    fun shelfCountsUseTheFrenchSingularUpToOne() {
        assertEquals(UiText.Plural(R.plurals.library_novels_count, 0), novelCount(0))
        assertEquals(UiText.Plural(R.plurals.library_novels_count, 1), novelCount(1))
        assertEquals(UiText.Plural(R.plurals.library_novels_count, 3), novelCount(3))
    }

    @Test
    fun untouchedShelvesReflectAllNoneAndMixedMemberships() {
        assertEquals(ToggleableState.On, shelfState(selection, 5))
        assertEquals(ToggleableState.Off, shelfState(selection, 8))
        assertEquals(ToggleableState.Indeterminate, shelfState(selection, 6))
    }

    @Test
    fun anExplicitChoiceReplacesAMixedState() {
        assertEquals(ToggleableState.On, ShelfDraft(listOf(6), emptyList()).stateOf(6, ToggleableState.Indeterminate))
        assertEquals(ToggleableState.Off, ShelfDraft(emptyList(), listOf(6)).stateOf(6, ToggleableState.Indeterminate))
    }

    @Test
    fun cyclingAMixedShelfRestoresTheUntouchedDraft() {
        val original = ShelfDraft(emptyList(), emptyList())
        val mixed = shelfState(selection, 6)
        val added = original.toggle(6, mixed)
        val removed = added.toggle(6, mixed)

        assertEquals(listOf(6L), added.present)
        assertEquals(listOf(6L), removed.absent)
        assertEquals(original, removed.toggle(6, mixed))
        assertEquals(original, original.toggle(5, ToggleableState.On).toggle(5, ToggleableState.On))
    }

    @Test
    fun oneNovelKeepsItsOtherCategoriesWhenTheDraftApplies() {
        val draft = ShelfDraft(emptyList(), emptyList()).toggle(7, ToggleableState.Off).toggle(5, ToggleableState.On)

        assertEquals(setOf(6L, 7L), draft.applyTo(setOf(5, 6)))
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
