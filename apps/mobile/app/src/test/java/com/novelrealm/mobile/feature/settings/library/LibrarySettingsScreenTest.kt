package com.novelrealm.mobile.feature.settings.library

import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySettingsScreenTest {
    private fun destinationRow(state: LibrarySettingsUiState): Preference.Choice<*> {
        val shelves = UiText.Resource(R.string.settings_shelves_title).toString()
        val group = libraryPreferences(state, UiText::toString) {}.single { it.title == shelves } as Preference.Group

        return group.items.first() as Preference.Choice<*>
    }

    @Test
    fun theDestinationRowShowsTheServerDefaultDisabledUntilTheAccountAnswers() {
        val row = destinationRow(LibrarySettingsUiState(LibraryLayout.GRID, busy = true))

        assertEquals(listOf(true, UiText.Resource(R.string.ui_shelf_destination_none_label).toString(), false),
            listOf(row.visible, row.subtitle, row.options.enabled))
    }

    @Test
    fun theDestinationRowTakesTheValueOfTheAccountOnceItAnswers() {
        val ask = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        val row = destinationRow(LibrarySettingsUiState(LibraryLayout.GRID, preference = ask))

        assertEquals(listOf(true, UiText.Resource(R.string.ui_shelf_destination_ask_label).toString(), true),
            listOf(row.visible, row.subtitle, row.options.enabled))
    }
}
