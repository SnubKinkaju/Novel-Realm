package com.novelrealm.mobile.core.designsystem.notice

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NrSnackbarHostTest {
    @get:Rule
    val compose = createComposeRule()

    private val bar = SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)
    private val first = NrNotice("first", "Lecture retirée", "Annuler")

    @Test
    fun shortNoticeFloatsAboveTheMeasuredDockAndThenNavigation() {
        val dock = mutableStateOf(72.dp)
        val queue = NrNoticeQueue(listOf(first)) { _, _ -> }
        compose.setContent {
            NovelRealmTheme(motion = NrMotion.Instant) {
                NrScreen(NrFrame.Detail(bottomBar = {
                    Spacer(Modifier.fillMaxWidth().height(dock.value).testTag("dock"))
                }), NrScreenFeedback(notices = queue, appearance = this)) {}
            }
        }

        for (height in listOf(72.dp, 0.dp)) {
            compose.runOnIdle { dock.value = height }

            val bounds = compose.onNode(bar).getUnclippedBoundsInRoot()
            val edge = compose.onNodeWithTag("dock").getUnclippedBoundsInRoot().top

            assertEquals(48f, (bounds.bottom - bounds.top).value, 0.6f)
            assertEquals(8f, (edge - bounds.bottom).value, 0.6f)
        }

        compose.onNodeWithContentDescription("Fermer le message").assertDoesNotExist()
    }

    @Test
    fun largeTypeKeepsTheActionBesideOneLineOfMessage() {
        val message = "Une lecture a été retirée de votre historique. ".repeat(6)
        val queue = NrNoticeQueue(listOf(first.copy(message = message))) { _, _ -> }
        compose.setContent {
            val density = Density(LocalDensity.current.density, 2f)
            CompositionLocalProvider(LocalDensity provides density) {
                NovelRealmTheme(motion = NrMotion.Instant) { Box(Modifier.width(320.dp)) { NrSnackbarHost(queue,
                    motion = this@NovelRealmTheme.motion) } }
            }
        }

        val label = compose.onNodeWithText(message, useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

        val text = label.getUnclippedBoundsInRoot()
        val action = compose.onNodeWithText("Annuler").getUnclippedBoundsInRoot()

        assertEquals(1, layouts.single().lineCount)
        assertTrue(layouts.single().isLineEllipsized(0))
        assertTrue(text.right <= action.left)
        assertTrue((action.bottom - action.top) >= 47.5.dp)
        assertEquals(((text.top + text.bottom) / 2).value, ((action.top + action.bottom) / 2).value, 0.6f)
    }

    @Test
    fun aShortDragCancelsWhileSwipeAndAccessibleDismissAdvanceTheQueue() {
        val results = mutableListOf<Pair<String, NrNoticeResult>>()
        val queue = NrNoticeQueue(listOf(first, first.copy(id = "second"))) { id, result -> results += id to result }
        compose.setContent { NovelRealmTheme(motion = NrMotion.Instant) { NrSnackbarHost(queue, motion =
            this@NovelRealmTheme.motion) } }

        compose.onNode(bar).performTouchInput {
            down(center)
            moveBy(Offset(width * 0.08f, 0f))
            up()
        }

        compose.runOnIdle { assertTrue(results.isEmpty()) }
        compose.onNode(bar).performTouchInput { swipeLeft() }
        compose.onNode(bar).performSemanticsAction(SemanticsActions.Dismiss)
        compose.onNode(bar).assertDoesNotExist()
        assertEquals(listOf("first" to NrNoticeResult.Dismissed, "second" to NrNoticeResult.Dismissed), results)
    }

    @Test
    fun androidCanExtendMessagesAndKeepAnActionAvailableIndefinitely() {
        val requests = mutableSetOf<Pair<Long, Boolean>>()
        val manager = object : AccessibilityManager {
            override fun calculateRecommendedTimeoutMillis(originalTimeoutMillis: Long, containsIcons: Boolean,
                containsText: Boolean, containsControls: Boolean): Long {
                if (containsText && !containsIcons) requests += originalTimeoutMillis to containsControls

                return if (containsControls) Long.MAX_VALUE else originalTimeoutMillis + 2_000L
            }
        }

        val results = mutableListOf<NrNoticeResult>()
        val pending = listOf(NrNotice("info", "Lecture enregistrée"), first)
        val queue = NrNoticeQueue(pending) { _, result -> results += result }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalAccessibilityManager provides manager) {
                NovelRealmTheme(motion = NrMotion.Instant) { NrSnackbarHost(queue, motion =
                    this@NovelRealmTheme.motion) }
            }
        }

        compose.mainClock.advanceTimeBy(4_100L)
        compose.onNodeWithText("Lecture enregistrée").assertExists()
        compose.mainClock.advanceTimeBy(2_100L)
        compose.mainClock.advanceTimeBy(30_000L)
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(listOf(NrNoticeResult.Expired, NrNoticeResult.Performed), results)
        assertEquals(setOf(4_000L to false, 6_000L to true), requests)
    }
}
