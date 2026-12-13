package com.novelrealm.mobile.core.ui.novel

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NovelGridItemTest {
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aCoverOffersIndependentOpenSelectAndLibraryActions() {
        var opens = 0
        var holds = 0
        var hearts = 0
        compose.setContent {
            NovelRealmTheme {
                NrNovelCard(NrNovelCardSpec(NovelGridCard("La vigie", null)),
                    NovelGridActions({ opens++ }, { holds++ }, { hearts++ }),
                    Modifier.width(150.dp))
            }
        }

        val card = compose.onNodeWithText("La vigie")
        card.performClick()
        card.performSemanticsAction(SemanticsActions.OnLongClick)
        card.performTouchInput { longClick() }
        compose.onNodeWithContentDescription(resources.getString(R.string.ui_novel_add_description)).performClick()

        compose.runOnIdle {
            assertEquals(1, opens)
            assertEquals(2, holds)
            assertEquals(1, hearts)
        }
    }

    @Test
    fun theUnreadBadgeSpeaksItsFullCountAcrossTheDisplayCap() {
        val count = mutableLongStateOf(0L)
        compose.setContent {
            NovelRealmTheme {
                NrNovelCard(NrNovelCardSpec(NovelGridCard("La vigie", null, unreadCount = count.longValue)),
                    NovelGridActions({}), Modifier.width(150.dp))
            }
        }

        compose.onNodeWithText("0").assertDoesNotExist()
        compose.runOnIdle { count.longValue = 1 }
        compose.onNodeWithContentDescription(resources.getQuantityString(R.plurals.ui_novel_unread_count, 1, 1), useUnmergedTree = true).assertExists()
        compose.runOnIdle { count.longValue = 1_245 }
        compose.onNodeWithText("999+", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription(resources.getQuantityString(R.plurals.ui_novel_unread_count, 1245, 1245), useUnmergedTree = true).assertExists()
    }
}
