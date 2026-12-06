package com.novelrealm.mobile.core.designsystem.gesture

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NrSwipeRowTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun crossingAndRetreatingCancelsAndOnlyTheReleasedSideCommits() {
        val actions = mutableListOf<String>()
        compose.setContent {
            NovelRealmTheme {
                NrSwipeRow(NrSwipeSpec("chapter", NrSwipeCommand("Lire", Icons.Outlined.Check) { actions += "read" },
                    NrSwipeCommand("Signet", Icons.Outlined.Bookmark) { actions += "save" },
                    activationDistance = 56.dp), Modifier.testTag("row")) {
                    NrListRow(NrRowSpec("La vigie"))
                }
            }
        }

        val row = compose.onNodeWithTag("row")
        row.performTouchInput {
            down(center)
            moveBy(Offset(width * 0.4f, 0f))
            moveBy(Offset(-width * 0.37f, 0f))
            up()
        }

        compose.runOnIdle { assertEquals(emptyList<String>(), actions) }

        row.performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.4f, 0f))
            up()
        }

        row.performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.4f, 0f))
            up()
        }

        compose.runOnIdle { assertEquals(listOf("save", "save"), actions) }
    }

    @Test
    fun staticRowsOfferNamedActionsWithoutAnOverflowButton() {
        var removed = false
        compose.setContent {
            NovelRealmTheme {
                NrSwipeRow(NrSwipeSpec("book", end = NrSwipeCommand("Retirer", Icons.Outlined.Check) { removed = true },
                    staticControls = true), Modifier.testTag("static")) {
                    NrListRow(NrRowSpec("Options du roman", onClick = {}))
                }
            }
        }

        compose.onNodeWithContentDescription("Actions de la ligne").assertDoesNotExist()
        compose.onNodeWithText("Options du roman").assertExists()

        val commands = compose.onNodeWithTag("static").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle {
            assertEquals(listOf("Retirer"), commands.map { it.label })
            commands.single().action()
            assertTrue(removed)
        }
    }
}
