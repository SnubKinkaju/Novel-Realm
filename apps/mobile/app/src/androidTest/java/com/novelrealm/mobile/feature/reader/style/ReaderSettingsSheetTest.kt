package com.novelrealm.mobile.feature.reader.style

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.novelrealm.mobile.core.data.preferences.ReaderFont
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.data.preferences.ReaderTheme
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReaderSettingsSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyReadingPreferenceCanBeChangedAndResetInsideTheSheet() {
        var preferences by mutableStateOf(ReaderPreferences.DEFAULT)
        compose.setContent {
            NovelRealmTheme {
                ReaderSettingsSheet(preferences, { preferences = it(preferences) },
                    onReset = { preferences = ReaderPreferences.DEFAULT }, onDismiss = {})
            }
        }

        compose.onNodeWithText("Sépia").performScrollTo().performClick()
        compose.onNodeWithText("Serif").performScrollTo().performClick()
        changeSlider("Taille du texte", 22f)
        changeSlider("Interligne", 2f)
        changeSlider("Espace entre les paragraphes", 1.8f)
        changeSlider("Marges latérales", 32f)
        listOf("Justifier le texte", "Garder l’écran allumé", "Plein écran", "Commentaires dans le texte",
            "Réactions sous les paragraphes").forEach { label ->
            compose.onNodeWithText(label).performScrollTo().performClick()
        }

        val expected = ReaderPreferences(fontSize = 22, lineHeight = 2f, paragraphGap = 1.8f,
            font = ReaderFont.SERIF, justify = true, theme = ReaderTheme.SEPIA, keepScreenOn = false,
            fullscreen = false, margin = 32, inTextComments = false, inTextReactions = false)
        compose.runOnIdle { assertEquals(expected, preferences) }

        val reset = compose.onNodeWithText("Rétablir les réglages par défaut").performScrollTo()
        val sheet = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Réglages de lecture"))
        assertEquals(sheet.fetchSemanticsNode().boundsInRoot.bottom, reset.fetchSemanticsNode().boundsInRoot.bottom, 1f)
        reset.performClick()
        compose.onNodeWithText("Réglages de lecture").assertIsDisplayed()
        compose.runOnIdle { assertEquals(ReaderPreferences.DEFAULT, preferences) }
    }

    private fun changeSlider(label: String, value: Float) {
        compose.onNodeWithContentDescription(label).performScrollTo().performSemanticsAction(
            SemanticsActions.SetProgress) { it(value) }
    }
}
