package com.novelrealm.mobile.core.ui.avatar

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.serviceLoaderEnabled
import com.novelrealm.mobile.core.data.source.index.ExtensionIcon
import com.novelrealm.mobile.core.data.source.index.sha256Hex
import com.novelrealm.mobile.core.data.source.siteicon.SiteIconFetcher
import com.novelrealm.mobile.core.data.source.siteicon.SiteIconKeyer
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatar
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSpec
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val NAME = "NovelBin"
private const val ICON_TAG = "icon"
private const val LETTER_TAG = "letter"
private const val LOAD_TIMEOUT_MILLIS = 5_000L

/** The logo NovelBin ships, from `apps/mobile/app`, where Gradle runs the unit tests, and the blue of its border. */
private val LOGO = File("../../../extensions/icons/novelbin.png").readBytes()
private val LOGO_BORDER = Color.rgb(20, 66, 93)
private const val COLOUR_TOLERANCE = 6
private const val OPAQUE = 255

private val ICON = ExtensionIcon("icons/novelbin.png", sha256Hex(LOGO))
private val UNREADABLE = ExtensionIcon("icons/unreadable.png", "0".repeat(64))

/** The icon of a source: its logo when the bytes at hand decode, else its letter, as before the logos. */
@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class SourceIconTest {

    @get:Rule
    val compose = createComposeRule()

    private val requests = AtomicInteger()

    @Before
    fun useTheLogosOfTheExtensions() {
        val counting = Interceptor { chain ->
            requests.incrementAndGet()
            chain.proceed()
        }

        val bytes = mapOf(ICON to LOGO, UNREADABLE to "not an image".encodeToByteArray())

        SingletonImageLoader.setUnsafe(ImageLoader.Builder(RuntimeEnvironment.getApplication())
            .serviceLoaderEnabled(false)
            .components {
                add(counting)
                add(SiteIconFetcher.Factory(bytes::get))
                add(SiteIconKeyer())
            }.build())
    }

    @After
    fun restoreTheImageLoader() = SingletonImageLoader.reset()

    private fun showBesideItsLetter(icon: ExtensionIcon?) = compose.setContent {
        Row {
            SourceIcon(NAME, icon, Modifier.testTag(ICON_TAG))
            NrAvatar(NrAvatarSpec(NAME, NAME.hashCode(), SourceIconSize.list), Modifier.testTag(LETTER_TAG))
        }
    }

    private fun capture(tag: String): Bitmap = compose.onNodeWithTag(tag).captureToImage().asAndroidBitmap()

    private fun drawsTheLetter(): Boolean = capture(ICON_TAG).borderColour() == capture(LETTER_TAG).borderColour()

    @Test
    fun aSiteWithALogoDrawsItInPlaceOfItsLetter() {
        showBesideItsLetter(ICON)

        compose.waitUntil(LOAD_TIMEOUT_MILLIS) { capture(ICON_TAG).borderColour().isNear(LOGO_BORDER) }

        assertFalse(drawsTheLetter())
        assertEquals(1, requests.get())
    }

    @Test
    fun aLogoThatFailsToDecodeFallsBackToTheLetter() {
        showBesideItsLetter(UNREADABLE)

        compose.waitUntil(LOAD_TIMEOUT_MILLIS) { drawsTheLetter() }

        assertEquals(1, requests.get())
    }

    @Test
    fun aSiteWithoutALogoDrawsItsLetterAndAsksForNoImage() {
        showBesideItsLetter(null)
        compose.waitForIdle()

        assertTrue(drawsTheLetter())
        assertEquals(OPAQUE, Color.alpha(capture(LETTER_TAG).borderColour()))
        assertEquals(0, requests.get())
    }
}

/** A point on the left border of the image, halfway down, away from the glyph of a letter and the drawing of a logo. */
private fun Bitmap.borderColour(): Int = getPixel(width / 10, height / 2)

private fun Int.isNear(expected: Int): Boolean = listOf(Color::red, Color::green, Color::blue)
    .all { channel -> abs(channel(this) - channel(expected)) <= COLOUR_TOLERANCE }
