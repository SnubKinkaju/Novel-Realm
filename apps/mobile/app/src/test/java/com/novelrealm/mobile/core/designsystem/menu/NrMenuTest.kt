package com.novelrealm.mobile.core.designsystem.menu

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class NrMenuTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun overflowClosesAfterOneActionAndCanOpenAgain() {
        var count = 0

        compose.setContent {
            NovelRealmTheme {
                NrMenuButton(listOf(NrMenuItemSpec("Update", { count++ })), label = "Options")
            }
        }

        compose.onNode(isPopup()).assertDoesNotExist()
        compose.onNodeWithContentDescription("Options").performClick()
        compose.onNode(isPopup()).assertExists()
        compose.onNodeWithText("Update").performClick()
        compose.onNode(isPopup()).assertDoesNotExist()
        compose.onNodeWithContentDescription("Options").performClick()
        compose.onNodeWithText("Update").performClick()

        compose.runOnIdle { assertEquals(2, count) }
    }

    @Test
    fun largeTextUsesTheFullDialogWithTheSameAction() {
        var count = 0

        compose.setContent {
            NovelRealmTheme {
                val density = Density(LocalDensity.current.density, MenuGeometry.LARGE_TYPE)

                CompositionLocalProvider(LocalDensity provides density) {
                    NrMenuButton(listOf(NrMenuItemSpec("Update", { count++ })), label = "Options")
                }
            }
        }

        compose.onNodeWithContentDescription("Options").performClick()
        compose.onNode(isDialog()).assertExists()
        compose.onNode(isPopup()).assertDoesNotExist()
        compose.onNodeWithText("Update").performClick()
        compose.onNode(isDialog()).assertDoesNotExist()

        compose.runOnIdle { assertEquals(1, count) }
    }
}
