package com.novelrealm.mobile.core.designsystem.previewmenu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NrPreviewMenuTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun oneAnchorOpensTheObjectAndOffersTheContextMenuOnHold() {
        var opens = 0
        var saves = 0
        compose.setContent {
            var expanded by remember { mutableStateOf(false) }
            NovelRealmTheme {
                NrPreviewMenu(NrMenuSpec(expanded, listOf(NrMenuItemSpec("Épingler", { saves++ }))),
                    NrPreviewEvents({ opens++ }, { expanded = true }, { expanded = false })) {
                    NrText(NrTextRole.Item, "La vigie")
                }
            }
        }

        compose.onAllNodes(hasClickAction()).assertCountEquals(1)

        val cover = compose.onNodeWithText("La vigie")
        cover.performClick()
        cover.performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Épingler").performClick()
        compose.onNodeWithText("Épingler").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, opens)
            assertEquals(1, saves)
        }
    }
}
