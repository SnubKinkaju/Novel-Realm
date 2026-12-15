package com.novelrealm.mobile.core.data.source.siteicon

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.fetch.SourceFetchResult
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import coil3.serviceLoaderEnabled
import com.novelrealm.mobile.core.data.source.index.ExtensionIcon
import com.novelrealm.mobile.core.data.source.index.sha256Hex
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A logo the folder of the extensions ships, from `apps/mobile/app`, where Gradle runs the unit tests. */
private val LOGO = File("../../../extensions/icons/novelbin.png").readBytes()
private val ICON = ExtensionIcon("icons/novelbin.png", sha256Hex(LOGO))
private const val DRAWN_SIDE = 96

/** The logos of the sites as Coil reads them: the bytes at hand, keyed by their sha256, never the network. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class SiteIconFetcherTest {

    private val context = RuntimeEnvironment.getApplication()

    private val reads = AtomicInteger()

    private val factory = SiteIconFetcher.Factory { icon ->
        reads.incrementAndGet()
        LOGO.takeIf { icon == ICON }
    }

    // No network fetcher at all, not even one the service loader finds: a logo that needed the network would fail.
    private val loader = ImageLoader.Builder(context).serviceLoaderEnabled(false).components {
        add(factory)
        add(SiteIconKeyer())
    }.build()

    @Test
    fun theFetcherHandsCoilTheBytesAtHand() = runBlocking {
        val result = factory.create(ICON, Options(context), loader).fetch() as SourceFetchResult

        assertArrayEquals(LOGO, result.source.source().readByteArray())
        assertEquals(DataSource.DISK, result.dataSource)
    }

    @Test
    fun aLogoWithoutBytesAtHandFails() {
        val missing = ExtensionIcon("icons/missing.png", "0".repeat(64))
        val fetcher = factory.create(missing, Options(context), loader)

        assertThrows(IOException::class.java) { runBlocking { fetcher.fetch() } }
    }

    @Test
    fun aLogoIsKeyedByItsSha256AndDecodedOnceThenServedFromMemory() = runBlocking {
        val request = ImageRequest.Builder(context).data(ICON).size(DRAWN_SIDE).build()

        val first = loader.execute(request) as SuccessResult
        val second = loader.execute(request) as SuccessResult

        assertEquals("site-icon;${ICON.sha256}", first.memoryCacheKey?.key)
        assertEquals(DRAWN_SIDE, first.image.width)
        assertEquals(DataSource.MEMORY_CACHE, second.dataSource)
        assertEquals(1, reads.get())
    }
}
