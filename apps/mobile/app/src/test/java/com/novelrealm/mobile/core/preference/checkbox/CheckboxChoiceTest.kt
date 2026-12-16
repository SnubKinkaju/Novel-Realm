package com.novelrealm.mobile.core.preference.checkbox

import androidx.compose.ui.state.ToggleableState
import org.junit.Assert.assertEquals
import org.junit.Test

class CheckboxChoiceTest {

    @Test
    fun aTapTurnsEachStateIntoTheNext() {
        assertEquals(CheckboxChoice.State.None("a"), CheckboxChoice.State.Checked("a").next())
        assertEquals(CheckboxChoice.TriState.Exclude("a"), CheckboxChoice.TriState.Include("a").next())
        assertEquals(CheckboxChoice.TriState.None("a"), CheckboxChoice.TriState.Exclude("a").next())
        assertEquals(TriStateFilter.ENABLED_NOT, TriStateFilter.ENABLED_IS.next())
        assertEquals(TriStateFilter.DISABLED, TriStateFilter.ENABLED_NOT.next())
    }

    @Test
    fun aListIsCheckedWhereTheConditionHoldsAndATriStateDrawsAsACheckbox() {
        val states = listOf(1, 2, 3).mapAsCheckboxChoice { it % 2 == 1 }

        assertEquals(listOf(true, false, true), states.map { it.isChecked })
        assertEquals(ToggleableState.Indeterminate, CheckboxChoice.TriState.Exclude(1).asToggleableState())
        assertEquals(ToggleableState.Off, CheckboxChoice.TriState.None(1).asToggleableState())
    }
}
