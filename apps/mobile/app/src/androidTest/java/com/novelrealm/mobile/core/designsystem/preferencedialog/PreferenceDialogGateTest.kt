package com.novelrealm.mobile.core.designsystem.preferencedialog

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PreferenceDialogGateTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun cancellingAnEditDiscardsItsDraft() {
        var applied = "À suivre"
        compose.setContent {
            NovelRealmTheme { EditTextPreferenceWidget("Étagère", applied, { applied = it }) }
        }

        compose.onNodeWithText("Étagère").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Romans")
        compose.onNodeWithText("Annuler").performClick()

        compose.runOnIdle { assertEquals("À suivre", applied) }
    }

    @Test
    fun checkedEntriesAreAppliedTogetherOnConfirmation() {
        var applied = emptySet<String>()
        compose.setContent {
            NovelRealmTheme {
                val entries = mapOf("reviews" to "Avis", "chapters" to "Chapitres")
                MultiSelectListPreferenceWidget("Alertes", applied, entries) { applied = it }
            }
        }

        compose.onNodeWithText("Alertes").performClick()
        compose.onNodeWithText("Avis").performClick()
        compose.onNodeWithText("Chapitres").performClick()
        compose.runOnIdle { assertEquals(emptySet<String>(), applied) }
        compose.onNodeWithText("Appliquer").performClick()
        compose.runOnIdle { assertEquals(setOf("reviews", "chapters"), applied) }
    }
}
