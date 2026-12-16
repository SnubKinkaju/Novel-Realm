package com.novelrealm.mobile.core.preference.settings

import com.novelrealm.mobile.core.data.preferences.AccentId
import com.novelrealm.mobile.core.data.preferences.AppTheme
import com.novelrealm.mobile.core.data.preferences.AppThemeChoice
import com.novelrealm.mobile.core.data.preferences.ThemeMode
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import com.novelrealm.mobile.core.preference.synced.SplitPreferenceStore
import com.novelrealm.mobile.core.ui.date.CalendarDateFormat
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UiPreferencesTest {

    @Test
    fun theAppearanceFollowsEachOfItsPreferences() = runTest {
        val preferences = UiPreferences(InMemoryPreferenceStore())
        val seen = mutableListOf<AppAppearance>()

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            preferences.appearanceChanges().collect(seen::add)
        }

        preferences.themeMode.set(ThemeMode.DARK)
        preferences.appTheme.set(AppTheme.NORD)
        preferences.themeDarkAmoled.set(true)

        val expected = AppAppearance(ThemeMode.DARK, AccentId.DEFAULT, AppThemeChoice(AppTheme.NORD, true))

        assertEquals(AppAppearance(), seen.first())
        assertEquals(expected, seen.last())
        assertEquals(expected, preferences.appearance())
    }

    @Test
    fun theThemeIsSyncedUnderTheIdsOfTheServerAndTheDateFormatStaysOnThePhone() {
        val device = InMemoryPreferenceStore()
        val synced = InMemoryPreferenceStore()
        val preferences = UiPreferences(SplitPreferenceStore(device, synced))

        preferences.themeMode.set(ThemeMode.DARK)
        preferences.accent.set(AccentId.AMBER)
        preferences.dateFormat.set(CalendarDateFormat.ISO)

        assertEquals(mapOf("themeMode" to ThemeMode.DARK, "accent" to AccentId.AMBER), synced.getAll())
        assertEquals(setOf(CalendarDateFormat.KEY), device.getAll().keys)
    }
}
