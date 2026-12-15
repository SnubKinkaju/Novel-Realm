package com.novelrealm.mobile.core.designsystem.preferencedialog

import com.novelrealm.mobile.core.designsystem.settingsitem.FilterChoice
import org.junit.Assert.assertEquals
import org.junit.Test

class TriStateListPreferenceWidgetTest {

    @Test
    fun anEntryGoesFromLeftAloneToIncludedToExcludedAndBack() {
        var selection = TriStateSelection()
        val seen = mutableListOf(selection.choiceOf("4"))

        repeat(3) {
            selection = selection.with("4", selection.choiceOf("4").next())
            seen += selection.choiceOf("4")
        }

        assertEquals(listOf(FilterChoice.Any, FilterChoice.Include, FilterChoice.Exclude, FilterChoice.Any), seen)
        assertEquals(TriStateSelection(), selection)
    }

    @Test
    fun anEntryIsNeverBothIncludedAndExcluded() {
        val selection = TriStateSelection(included = setOf("4"), excluded = setOf("5")).with("5", FilterChoice.Include)

        assertEquals(TriStateSelection(included = setOf("4", "5")), selection)
    }
}
