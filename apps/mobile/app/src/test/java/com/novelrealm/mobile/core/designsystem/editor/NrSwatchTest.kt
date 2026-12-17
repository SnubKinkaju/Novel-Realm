package com.novelrealm.mobile.core.designsystem.editor

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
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
class NrSwatchTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun savingLocksTheProfilePaletteWhileAFadedPictureStillOffersRetry() {
        val brush = Brush.linearGradient(listOf(Color.Red, Color.Blue))
        val palette = NrSwatchSpec("Palette", selected = true, palette = brush, enabled = false)
        val picture = NrSwatchSpec("Photo", dimmed = true, picture = true)
        val events = mutableListOf<String>()

        compose.setContent {
            NovelRealmTheme {
                Row {
                    NrSwatch(palette, { events += "save" }) {}
                    NrSwatch(picture, { events += "retry" }) {}
                }
            }
        }

        compose.onNodeWithContentDescription("Palette").assertIsNotEnabled().assertIsSelected()
        compose.onNodeWithContentDescription("Photo").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf("retry"), events) }
    }
}
