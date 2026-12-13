package com.novelrealm.mobile.core.ui.novel

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import java.text.NumberFormat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BookRailTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theArtworkTitleAndChapterProgressShareOneResumeTarget() {
        val percent = NumberFormat.getPercentInstance(resources.configuration.locales[0]).format(0.38)
        val progress = resources.getString(R.string.ui_chapter_progress_state, percent)
        var opens = 0
        compose.setContent {
            NovelRealmTheme {
                ResumeHero(ResumeHeroSpec(NovelGridCard("La vigie", null), "Chapitre 8", 0.38f), { opens++ })
            }
        }

        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
        compose.onNodeWithText(progress).assertDoesNotExist()
        compose.onNodeWithText("La vigie").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,
            progress)).performClick()
        compose.runOnIdle { assertEquals(1, opens) }
    }
}
