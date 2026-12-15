package com.novelrealm.mobile.feature.settings.library

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.data.library.refresh.DeviceRestriction
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettings
import com.novelrealm.mobile.core.designsystem.preferencescreen.Preference
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryUpdatePreferencesTest {

    private val label: (UiText) -> String = { text ->
        when (text) {
            UiText.Resource(R.string.settings_library_update_all_shelves_label) -> "All"
            UiText.Resource(R.string.settings_library_update_no_shelf_label) -> "None"
            is UiText.Resource -> text.args.joinToString(prefix = "${text.id}:")
            else -> text.toString()
        }
    }

    private val shelves = mapOf(0L to "Default", 4L to "Reading", 5L to "Done")

    private fun summary(included: Set<Long>, excluded: Set<Long>) =
        shelvesSummary(shelves, included, excluded, label).lines().map { it.substringAfter(":") }

    @Test
    fun theShelvesOfTheUpdateAreSummedUpAsMihonSumsUpItsCategories() {
        assertEquals(listOf("All", "None"), summary(emptySet(), emptySet()))
        assertEquals(listOf("Reading", "Done"), summary(setOf(4L), setOf(5L)))
        assertEquals(listOf("All", "None"), summary(shelves.keys, emptySet()))
        assertEquals(listOf("None", "All"), summary(emptySet(), shelves.keys))
    }

    @Test
    fun theDeviceRestrictionsShowOnlyOnceTheUpdateIsAutomatic() {
        fun restrictions(hours: Int): Preference.MultiChoice {
            val state = LibrarySettingsUiState(LibraryLayout.GRID,
                update = LibraryUpdateSettings(intervalHours = hours))

            return libraryUpdatePreferences(state, label) {}.items.filterIsInstance<Preference.MultiChoice>().first()
        }

        assertEquals(listOf(false, true), listOf(restrictions(0).visible, restrictions(24).visible))
        assertEquals(setOf(DeviceRestriction.ONLY_ON_WIFI.key), restrictions(24).values)
    }

    @Test
    fun choosingAnIntervalAsksTheViewModelToKeepIt() {
        val actions = mutableListOf<LibrarySettingsAction>()
        val state = LibrarySettingsUiState(LibraryLayout.GRID)
        val interval = libraryUpdatePreferences(state, label) { actions += it }.items
            .filterIsInstance<Preference.Choice<Int>>().single()

        interval.onChange(72)

        val change = actions.filterIsInstance<LibrarySettingsAction.Update>().single().change

        assertEquals(72, change(LibraryUpdateSettings()).intervalHours)
        assertEquals(LibraryUpdateSettings.INTERVALS, interval.entries.keys.toList())
    }
}
