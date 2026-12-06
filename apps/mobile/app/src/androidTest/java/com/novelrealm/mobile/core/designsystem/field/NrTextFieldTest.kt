package com.novelrealm.mobile.core.designsystem.field

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NrTextFieldTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun revealingAndClearingAPasswordKeepsTheFieldAndItsImeAction() {
        var submits = 0
        compose.setContent {
            var value by remember { mutableStateOf(TextFieldValue()) }
            NovelRealmTheme {
                NrTextField(NrFieldModel(value, "Mot de passe", NrFieldKind.Password, imeAction = ImeAction.Done),
                    NrFieldEvents({ value = it }, KeyboardActions(onDone = { submits++ })))
            }
        }

        val field = compose.onNode(hasSetTextAction())
        field.performClick().performTextInput("essai")
        field.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        compose.onNodeWithContentDescription("Afficher le mot de passe").performClick()
        compose.onNodeWithContentDescription("Masquer le mot de passe").assertExists()
        field.performImeAction()
        compose.onNodeWithContentDescription("Effacer le champ").performClick()
        field.assertIsFocused()
        compose.onNodeWithContentDescription("Effacer le champ").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, submits) }
    }

    @Test
    fun aDisabledSearchKeepsItsErrorWithoutOfferingToClearTheQuery() {
        compose.setContent {
            NovelRealmTheme {
                NrSearchField(TextFieldValue("mer"), NrSearchEvents("Rechercher", {}),
                    state = NrSearchOptions(enabled = false, error = "Recherche indisponible"))
            }
        }

        compose.onNodeWithContentDescription("Rechercher").assertIsNotEnabled()
        compose.onNodeWithText("Recherche indisponible").assertExists()
        compose.onNodeWithContentDescription("Effacer la recherche").assertDoesNotExist()
    }
}
