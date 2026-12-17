package com.novelrealm.mobile.core.designsystem.notice

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class NrSnackbarHostTest {
    @get:Rule val compose = createComposeRule()

    private val first = NrNotice("first", "Removed", "Undo")
    private val second = first.copy(id = "second")
    private val bar = SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)

    @Test
    fun aPromptWithAnExplicitDismissButtonWaitsForTheReadersChoice() {
        val results = mutableListOf<NrNoticeResult>()
        val prompt = first.copy(withDismissAction = true, indefinite = true)
        val queue = NrNoticeQueue(listOf(prompt)) { _, result -> results.add(result) }

        compose.setContent { NovelRealmTheme { NrSnackbarHost(queue) } }
        compose.mainClock.advanceTimeBy(30_000L)
        compose.onNodeWithText("Undo").performClick()
        compose.onNode(bar).assertDoesNotExist()

        assertEquals(listOf(NrNoticeResult.Performed), results)
    }

    @Test
    fun twoMatchingNoticesDeliverTheirOwnActionOrDismissalExactlyOnce() {
        val results = mutableListOf<Pair<String, NrNoticeResult>>()
        val queue = NrNoticeQueue(listOf(first, second)) { id, result -> results.add(id to result) }

        compose.setContent { NovelRealmTheme { NrSnackbarHost(queue) } }
        compose.onNodeWithText("Undo").performClick()
        compose.onNode(bar).performSemanticsAction(SemanticsActions.Dismiss)
        compose.onNode(bar).assertDoesNotExist()

        assertEquals(listOf("first" to NrNoticeResult.Performed, "second" to NrNoticeResult.Dismissed), results)
    }

    @Test
    fun aWithdrawnNoticeCannotAffectTheNextOne() {
        val results = mutableListOf<Pair<String, NrNoticeResult>>()
        val pending = mutableStateOf(listOf(first))

        compose.setContent {
            val queue = NrNoticeQueue(pending.value) { id, result -> results.add(id to result) }

            NovelRealmTheme { NrSnackbarHost(queue) }
        }

        compose.onNodeWithText("Undo").assertExists()
        compose.runOnIdle { pending.value = listOf(second) }
        compose.onNode(bar).performTouchInput { swipeLeft() }
        compose.onNode(bar).assertDoesNotExist()

        assertEquals(listOf("second" to NrNoticeResult.Dismissed), results)
    }
}
