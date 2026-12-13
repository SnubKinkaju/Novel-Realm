package com.novelrealm.mobile.core.designsystem.appbar

import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SelectionBarsGateTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun bulkCommandsExposeOneNamedTargetAndInvokeTheirCallbacks() {
        var chosen = ""
        val actions = listOf("Lire", "Épingler", "Archiver", "Retirer").map { label ->
            SelectionCommand(label, Icons.Outlined.Check, { chosen = label })
        }

        compose.setContent {
            NovelRealmTheme {
                Column {
                    SelectionAppBar(2, {}) {
                        SelectionOverflow(listOf(NrMenuItemSpec(resources.getString(R.string.kit_selection_all_label), { chosen = "all" })))
                    }

                    SelectionActionBar(true, actions)
                }
            }
        }

        actions.forEach { compose.onAllNodesWithContentDescription(it.title).assertCountEquals(1) }
        compose.onAllNodesWithContentDescription(resources.getString(R.string.kit_selection_more_description)).assertCountEquals(1)
        compose.onNodeWithContentDescription(resources.getString(R.string.kit_selection_more_description)).performClick()
        compose.onNodeWithText(resources.getString(R.string.kit_selection_all_label)).performClick()
        compose.runOnIdle { assertEquals("all", chosen) }
        compose.onNodeWithContentDescription(resources.getQuantityString(R.plurals.kit_selection_count, 2, 2)).assertExists()
        compose.onNodeWithContentDescription(resources.getString(R.string.kit_selection_exit_description)).assertExists()
        compose.onNodeWithContentDescription("Retirer").performClick()
        compose.runOnIdle { assertEquals("Retirer", chosen) }
    }
}
