package com.novelrealm.mobile.core.ui.novel

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BookRailTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theArtworkTitleAndChapterProgressShareOneResumeTarget() {
        var opens = 0
        compose.setContent {
            NovelRealmTheme {
                ResumeHero(ResumeHeroSpec(NovelGridCard("La vigie", null), "Chapitre 8", 0.38f), { opens++ })
            }
        }

        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
        compose.onNodeWithText("38 % du chapitre").assertDoesNotExist()
        compose.onNodeWithText("La vigie").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,
            "38 % du chapitre")).performClick()
        compose.runOnIdle { assertEquals(1, opens) }
    }
}
