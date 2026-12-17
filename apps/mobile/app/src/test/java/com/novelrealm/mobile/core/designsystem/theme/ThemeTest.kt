package com.novelrealm.mobile.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.seedtheme.SeedTheme
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class ThemeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun aBannerChangesOnlyThePaletteAndTracksMotionChanges() {
        val mode = mutableStateOf(NrMotion.Reduced)
        var original = Color.Unspecified
        var seeded = Color.Unspecified
        var motion: NrMotion? = null
        var scheme: MotionScheme? = null

        compose.setContent {
            NovelRealmTheme(darkTheme = true, motion = mode.value) {
                original = MaterialTheme.colorScheme.primary

                SeedTheme(Color.Green.toArgb()) {
                    seeded = MaterialTheme.colorScheme.primary
                    motion = materialAppearance().motion
                    scheme = MaterialTheme.motionScheme

                    assertEquals(Typography, MaterialTheme.typography)
                    assertEquals(NrShape.material, MaterialTheme.shapes)
                }
            }
        }

        compose.runOnIdle {
            assertNotEquals(original, seeded)
            assertEquals(NrMotion.Reduced, motion)
            assertSame(NrMotion.Reduced.scheme, scheme)
            mode.value = NrMotion.Instant
        }

        compose.runOnIdle {
            assertEquals(NrMotion.Instant, motion)
            assertSame(NrMotion.Instant.scheme, scheme)
            mode.value = NrMotion.Full
        }

        compose.runOnIdle {
            assertEquals(MotionScheme.expressive().defaultSpatialSpec<Float>(), scheme?.defaultSpatialSpec<Float>())
        }
    }
}
