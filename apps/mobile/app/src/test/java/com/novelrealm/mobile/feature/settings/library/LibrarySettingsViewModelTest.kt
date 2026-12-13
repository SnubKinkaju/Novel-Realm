package com.novelrealm.mobile.feature.settings.library

import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfDestinationChoice
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibrarySettingsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val api = LibraryScreenApiStub()
    private val display = LibraryDisplayStore(InMemorySharedPreferences())
    private val filing = ShelfFilingRepository(api, api, api, FakeCategoryApi())

    @Test
    fun theSelectedShelfIsReadBackFromTheAccountOnAnotherVisit() = runTest {
        val model = LibrarySettingsViewModel(display, filing)
        val shelf = api.shelves.last()
        val preference = ShelfPreferenceResponse(shelf.id, ShelfDestinationType.CATEGORY)

        model.onAction(LibrarySettingsAction.Destination(preference))

        val next = LibrarySettingsViewModel(display, filing)
        next.onAction(LibrarySettingsAction.Refresh)

        val restored = next.uiState.value
        assertEquals(preference, restored.preference)
        assertEquals(UiText.Raw(shelf.name),
            ShelfDestinationChoice(restored.shelves, restored.preference).entries[preference])
    }

    @Test
    fun changingTheDefaultLayoutPreservesExistingLibraryDisplayOptions() = runTest {
        val previous = LibraryDisplay(portraitColumns = 2, landscapeColumns = 5, unreadBadge = false)
        display.write(previous)

        val model = LibrarySettingsViewModel(display, filing)

        model.onAction(LibrarySettingsAction.Layout(LibraryLayout.DENSE))

        assertEquals(previous.copy(layout = LibraryLayout.DENSE), display.read())
        assertEquals(LibraryLayout.DENSE, model.uiState.value.layout)
    }
}
