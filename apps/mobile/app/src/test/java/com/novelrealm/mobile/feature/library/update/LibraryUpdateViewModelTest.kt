package com.novelrealm.mobile.feature.library.update

import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateRequestStore
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateScope
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibraryUpdateViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val requests = LibraryUpdateRequestStore()
    private val model by lazy { LibraryUpdateViewModel(requests) }

    @Test
    fun theUpdateSaysWhatItUpdatesOrThatOneIsAlreadyRunning() {
        val notices = listOf(LibraryUpdateScope.Shelf(4), LibraryUpdateScope.Library, null, LibraryUpdateScope.Library)
            .map { scope ->
                if (scope == null) requests.finished() else model.onAction(LibraryUpdateAction.Update(scope))
                model.uiState.value.notice
            }

        model.onAction(LibraryUpdateAction.NoticeShown)

        assertEquals(listOf(UiText.Resource(R.string.library_updating_shelf_message),
            UiText.Resource(R.string.library_update_running_message),
            UiText.Resource(R.string.library_update_running_message),
            UiText.Resource(R.string.library_updating_library_message)), notices)
        assertEquals(null, model.uiState.value.notice)
    }

    @Test
    fun theScreenCountsTheUpdatesThatEnded() {
        requests.finished()

        val before = model.uiState.value.ended

        requests.finished()

        assertEquals(listOf(1, 2), listOf(before, model.uiState.value.ended))
    }

    @Test
    fun thePullUpdatesTheShelfOnScreenOrTheNovelsOnNone() {
        val shelf = LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 4)

        assertEquals(listOf(LibraryUpdateScope.Shelf(4), LibraryUpdateScope.Unshelved, LibraryUpdateScope.Unshelved),
            listOf(shelf.updateScope(), LibraryCriteria(scope = ShelfScopeType.ALL).updateScope(),
                LibraryCriteria(scope = ShelfScopeType.UNCATEGORIZED).updateScope()))
    }
}
