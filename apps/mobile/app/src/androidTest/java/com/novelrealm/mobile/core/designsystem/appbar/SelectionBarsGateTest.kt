package com.novelrealm.mobile.core.designsystem.appbar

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
                        SelectionOverflow(listOf(NrMenuItemSpec("Tout sélectionner", { chosen = "all" })))
                    }

                    SelectionActionBar(true, actions)
                }
            }
        }

        actions.forEach { compose.onAllNodesWithContentDescription(it.title).assertCountEquals(1) }
        compose.onAllNodesWithContentDescription("Autres actions").assertCountEquals(1)
        compose.onNodeWithContentDescription("Autres actions").performClick()
        compose.onNodeWithText("Tout sélectionner").performClick()
        compose.runOnIdle { assertEquals("all", chosen) }
        compose.onNodeWithContentDescription("2 sélectionnés").assertExists()
        compose.onNodeWithContentDescription("Quitter la sélection").assertExists()
        compose.onNodeWithContentDescription("Retirer").performClick()
        compose.runOnIdle { assertEquals("Retirer", chosen) }
    }
}
