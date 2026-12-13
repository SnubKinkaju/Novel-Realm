package com.novelrealm.mobile.core.designsystem.choice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Rule
import org.junit.Test

class NrChoiceGateTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aMixedShelfRemainsSelectedAcrossSearchAndClear() {
        compose.setContent {
            var query by remember { mutableStateOf(TextFieldValue()) }
            var choice by remember { mutableStateOf(ToggleableState.Indeterminate) }
            val rows = listOf(NrPickerRow("a", "Étagère marine", choice), NrPickerRow("b", "Favoris"))
            NovelRealmTheme {
                NrPickerScreen(NrPickerSpec("Choisir", rows, query, NrPickerMode.Mixed),
                    NrPickerEvents({ query = it }, { choice = ToggleableState.On }, {}, {}))
            }
        }

        compose.onNodeWithText("Étagère marine").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ToggleableState, ToggleableState.Indeterminate))
        compose.onNodeWithContentDescription(resources.getString(R.string.common_search)).performTextInput("marine")
        compose.onNodeWithText("Favoris").assertDoesNotExist()
        compose.onNodeWithText("Étagère marine").performClick().assertIsOn()
        compose.onNodeWithContentDescription(resources.getString(R.string.kit_search_clear_query_description)).performClick()
        compose.onNodeWithText("Favoris").assertExists()
        compose.onNodeWithText("Étagère marine").assertIsOn()
    }
}
