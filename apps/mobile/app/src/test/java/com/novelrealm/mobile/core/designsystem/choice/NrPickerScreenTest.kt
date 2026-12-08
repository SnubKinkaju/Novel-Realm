package com.novelrealm.mobile.core.designsystem.choice

import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class NrPickerScreenTest {
    private val favorites = NrPickerRow("fav", "Favoris", ToggleableState.Indeterminate, supporting = "Épopées")
    private val sea = NrPickerRow("sea", "Marées")
    private val picker = NrPickerSpec("Choisir", listOf(favorites, sea), TextFieldValue())

    @Test
    fun searchMatchesTheAccentInsensitiveNameOrSupportingTextAndPreservesTheDraft() {
        assertEquals(listOf(sea), picker.copy(query = TextFieldValue(" MAREE ")).filteredRows())
        assertEquals(listOf(favorites), picker.copy(query = TextFieldValue("epopee")).filteredRows())
        assertEquals(listOf(favorites, sea), picker.filteredRows())
        assertEquals(emptyList<NrPickerRow>(), picker.copy(query = TextFieldValue("désert")).filteredRows())
    }

    @Test
    fun pickerKeepsContiguousWordsAfterFoldingAndTrimming() {
        val row = NrPickerRow("marges", "Marges latérales")
        val picker = NrPickerSpec("Choisir", listOf(row), TextFieldValue("  MARGES LATERALES  "))

        assertEquals(listOf(row), picker.filteredRows())
        assertEquals(emptyList<NrPickerRow>(), picker.copy(query = TextFieldValue("latérales marges")).filteredRows())
    }
}
