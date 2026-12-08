package com.novelrealm.mobile.core.designsystem.settingsitem

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsItemsTest {
    @Test
    fun cyclingThroughAFilterReturnsToItsUnfilteredValue() {
        assertEquals(FilterChoice.Include, FilterChoice.Any.next())
        assertEquals(FilterChoice.Exclude, FilterChoice.Include.next())
        assertEquals(FilterChoice.Any, FilterChoice.Exclude.next())
    }
}
