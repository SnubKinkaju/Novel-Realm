package com.novelrealm.mobile.feature.settings.library

import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettings
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettingsStore
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfDestinationChoice
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private const val ACCOUNT = 7L

class LibrarySettingsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val api = LibraryScreenApiStub()
    private val display = LibraryDisplayStore(InMemorySharedPreferences())
    private val filing = ShelfFilingRepository(api, api, api, FakeCategoryApi())
    private val updates = LibraryUpdateSettingsStore(InMemorySharedPreferences())
    private val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() }).apply {
        onAuthenticated("token", "Lia", ACCOUNT)
    }

    @Test
    fun theSelectedShelfIsReadBackFromTheAccountOnAnotherVisit() = runTest {
        val model = LibrarySettingsViewModel(display, filing, updates, session)
        val shelf = api.shelves.last()
        val preference = ShelfPreferenceResponse(shelf.id, ShelfDestinationType.CATEGORY)

        model.onAction(LibrarySettingsAction.Destination(preference))

        val next = LibrarySettingsViewModel(display, filing, updates, session)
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

        val model = LibrarySettingsViewModel(display, filing, updates, session)

        model.onAction(LibrarySettingsAction.Layout(LibraryLayout.DENSE))

        assertEquals(previous.copy(layout = LibraryLayout.DENSE), display.read())
        assertEquals(LibraryLayout.DENSE, model.uiState.value.layout)
    }

    @Test
    fun choosingAnIntervalTurnsTheAutomaticUpdateOnAsChosenOnThisDevice() = runTest {
        val model = LibrarySettingsViewModel(display, filing, updates, session)

        model.onAction(LibrarySettingsAction.Update { it.copy(intervalHours = LibraryUpdateSettings.DAILY) })

        assertEquals(LibraryUpdateSettings(intervalHours = LibraryUpdateSettings.DAILY, chosen = true),
            updates.settings.value)
        assertEquals(updates.settings.value, model.uiState.value.update)
    }

    @Test
    fun theShelvesOfTheUpdateBelongToTheMemberSignedIn() = runTest {
        updates.update { it.withShelves(8L, setOf(1L), emptySet()) }

        val model = LibrarySettingsViewModel(display, filing, updates, session)

        model.onAction(LibrarySettingsAction.UpdateShelves(setOf(2L), setOf(0L)))

        val settings = model.uiState.value.update
        assertEquals(listOf(setOf(2L), setOf(0L), setOf(1L)),
            listOf(settings.included(ACCOUNT), settings.excluded(ACCOUNT), settings.included(8L)))
    }
}
