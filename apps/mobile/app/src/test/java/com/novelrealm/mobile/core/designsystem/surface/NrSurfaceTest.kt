package com.novelrealm.mobile.core.designsystem.surface

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
class NrSurfaceTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun aProfileColourProvidesItsOwnContentInk() {
        val tint = NrSurfaceTint(Color.Black, Color.Yellow)
        var ink = Color.Unspecified

        compose.setContent {
            NovelRealmTheme {
                NrSurface(NrSurfaceSpec(tint = tint)) { ink = LocalContentColor.current }
            }
        }

        compose.runOnIdle { assertEquals(tint.ink, ink) }
    }

    @Test
    fun anInteractiveSurfaceUsesTheSamePaletteAndExposesOneClick() {
        var ink = Color.Unspecified
        var expected = Color.Unspecified
        var taps = 0

        compose.setContent {
            NovelRealmTheme {
                expected = MaterialTheme.colorScheme.onPrimary
                NrSurface(NrSurfaceSpec(NrSurfaceRole.Primary), Modifier.testTag("action"), onClick = { taps++ }) {
                    ink = LocalContentColor.current
                }
            }
        }

        compose.onNodeWithTag("action").assertHasClickAction().performClick()
        compose.runOnIdle {
            assertEquals(expected, ink)
            assertEquals(1, taps)
        }
    }

    @Test
    fun aLabelledSurfaceKeepsTheActionOnItsButtonNode() {
        var taps = 0

        compose.setContent {
            NovelRealmTheme {
                NrSurface(NrSurfaceSpec(clickLabel = "Next"), Modifier.testTag("card"), onClick = { taps++ }) {}
            }
        }

        val button = compose.onNodeWithTag("card")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        val action = button.fetchSemanticsNode().config[SemanticsActions.OnClick]

        assertEquals("Next", action.label)
        button.performClick()
        compose.runOnIdle { assertEquals(1, taps) }
    }
}
