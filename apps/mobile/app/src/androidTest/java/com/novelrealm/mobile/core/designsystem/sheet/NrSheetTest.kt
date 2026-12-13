package com.novelrealm.mobile.core.designsystem.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Rule
import org.junit.Test

class NrSheetTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun anExpandedConsultationClosesFromItsAccessibleAction() {
        compose.setContent {
            var visible by remember { mutableStateOf(true) }
            NovelRealmTheme {
                if (visible) NrSheet(NrSheetSpec("Ce passage", initiallyExpanded = true), { visible = false }) {
                    Column(Modifier.fillMaxHeight()) { Text("Réponse") }
                }
            }
        }

        compose.onNodeWithText("Réponse").assertIsDisplayed()
        compose.onNodeWithContentDescription(resources.getString(R.string.common_close)).performClick()
        compose.onNodeWithText("Ce passage").assertDoesNotExist()
    }
}
