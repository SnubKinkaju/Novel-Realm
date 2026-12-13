package com.novelrealm.mobile.core.designsystem.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.settingsitem.RadioItem
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TabbedDialogTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun dismissingWithAndroidBackKeepsTheLatestDisplayChoice() {
        compose.setContent {
            DisplayChoiceSheet()
        }

        compose.onNodeWithText(resources.getString(R.string.common_display_label)).performClick()
        compose.onNodeWithText("Confortable").performClick()
        Espresso.pressBack()
        compose.onNodeWithText("Grille confortable").assertIsDisplayed()
    }

    @Test
    fun aChoiceAppliesImmediatelyAndSurvivesChangingTabs() {
        var applications = 0
        compose.setContent {
            var comfortable by remember { mutableStateOf(false) }
            NovelRealmTheme {
                TabbedDialog({}) { page ->
                    Column {
                        if (page == 2) RadioItem("Confortable", comfortable) {
                            comfortable = true
                            applications++
                        }
                    }
                }
            }
        }

        compose.onNodeWithText(resources.getString(R.string.common_display_label)).performClick()
        compose.onNodeWithText("Confortable").performClick()
        compose.onNodeWithText(resources.getString(R.string.kit_sort_tab_label)).performClick()
        compose.onNodeWithText(resources.getString(R.string.common_display_label)).performClick()
        compose.onNodeWithText("Confortable").assertIsSelected()
        compose.runOnIdle { assertEquals(1, applications) }
    }
}

@Composable
private fun DisplayChoiceSheet() {
    var sheet by remember { mutableStateOf(true to false) }
    NovelRealmTheme {
        val current = sheet

        if (current.first) {
            TabbedDialog({ sheet = current.copy(first = false) }) { page ->
                if (page == 2) RadioItem("Confortable", current.second) {
                    sheet = current.copy(second = true)
                }
            }
        } else {
            Text(if (current.second) "Grille confortable" else "Grille compacte")
        }
    }
}
