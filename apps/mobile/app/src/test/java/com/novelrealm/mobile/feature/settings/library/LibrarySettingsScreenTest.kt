package com.novelrealm.mobile.feature.settings.library

import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySettingsScreenTest {
    private fun destinationRow(state: LibrarySettingsUiState): Preference.Choice<*> {
        val group = libraryPreferences(state) {}.last() as Preference.Group

        return group.items.first() as Preference.Choice<*>
    }

    @Test
    fun theDestinationRowShowsTheServerDefaultDisabledUntilTheAccountAnswers() {
        val row = destinationRow(LibrarySettingsUiState(LibraryLayout.GRID, busy = true))

        assertEquals(listOf(true, "Sans étagère", false), listOf(row.visible, row.subtitle, row.options.enabled))
    }

    @Test
    fun theDestinationRowTakesTheValueOfTheAccountOnceItAnswers() {
        val ask = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        val row = destinationRow(LibrarySettingsUiState(LibraryLayout.GRID, preference = ask))

        assertEquals(listOf(true, "Toujours demander", true), listOf(row.visible, row.subtitle, row.options.enabled))
    }
}
