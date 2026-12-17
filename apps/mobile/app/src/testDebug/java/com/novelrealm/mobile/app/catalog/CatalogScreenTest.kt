package com.novelrealm.mobile.app.catalog

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

private const val BEYOND_SHORT_TIMEOUT = 30_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class CatalogScreenTest {
    @get:Rule val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()
    private val bar = SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)

    private fun openMessages() {
        compose.setContent { NovelRealmTheme { CatalogScreen("feedback", {}, appearance = this) } }
        compose.onNodeWithContentDescription("État de la liste").performClick()
        compose.onNodeWithText("Messages et actions").performClick()
    }

    @Test
    fun retryWaitsForTheReaderAndCanBePreviewedAgain() {
        openMessages()
        compose.onNodeWithText("Réessayer après une erreur").performClick()
        compose.mainClock.advanceTimeBy(BEYOND_SHORT_TIMEOUT)
        compose.onNodeWithText(context.getString(R.string.common_retry)).performClick()
        compose.onNode(bar).assertDoesNotExist()

        compose.onNodeWithText("Réessayer après une erreur").performClick()
        compose.onNodeWithText(context.getString(R.string.error_site_connection_message)).assertExists()
        compose.onNode(bar).performSemanticsAction(SemanticsActions.Dismiss)
        compose.onNode(bar).assertDoesNotExist()
    }

    @Test
    fun theBriefMessageExpiresAndTheAndroidToastUsesNoBar() {
        openMessages()
        compose.onNodeWithText("Message bref").performClick()
        compose.onNodeWithText(context.getString(R.string.history_no_next_chapter_message)).assertExists()
        compose.mainClock.advanceTimeBy(BEYOND_SHORT_TIMEOUT)
        compose.onNode(bar).assertDoesNotExist()

        compose.onNodeWithText("Toast Android").performClick()
        compose.waitForIdle()

        assertEquals(context.getString(R.string.settings_cookies_cleared_message), ShadowToast.getTextOfLatestToast())
        compose.onNode(bar).assertDoesNotExist()
    }
}
