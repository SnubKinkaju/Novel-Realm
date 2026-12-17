package com.novelrealm.mobile.feature.socialfeed.composertools

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class ComposerToolbarTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun onlyEnabledToolsFireAndTheSpoilerSwitchAnnouncesItsState() {
        val context = RuntimeEnvironment.getApplication()
        val spoiler = mutableStateOf(false)
        val clicks = mutableListOf<String>()

        compose.setContent {
            NovelRealmTheme {
                val tools = ComposerTools(photo = false, card = true, novel = true, spoiler = spoiler.value,
                    onPhoto = { clicks += "photo" }, onCard = { clicks += "card" }, onNovel = { clicks += "novel" },
                    onSpoiler = { spoiler.value = !spoiler.value })

                ComposerToolbar(tools, length = 0, limit = 1)
            }
        }

        compose.onNodeWithText(context.getString(R.string.feed_tool_photo_label))
            .assertIsNotEnabled().performTouchInput { click() }
        compose.onNodeWithText(context.getString(R.string.feed_tool_card_label))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).performClick()
        compose.onNodeWithText(context.getString(R.string.feed_tool_novel_label)).performClick()

        val toggle = compose.onNodeWithText(context.getString(R.string.feed_tool_spoiler_label))

        toggle.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).assertIsOff().performClick()
        toggle.assertIsOn().performClick()
        toggle.assertIsOff()
        compose.runOnIdle { assertEquals(listOf("card", "novel"), clicks) }
    }
}
