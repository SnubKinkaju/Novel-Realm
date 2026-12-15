package com.novelrealm.mobile.core.ui.image

import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val URL = "https://images.example.org/covers/brumes.jpg"
private const val COVERS_BYTES = 1_000_000L
private val IMAGE = byteArrayOf(1, 2, 3, 4, 5)

/** The network of the images, Coil's fetcher of addresses, which may go offline. */
private class FakeNetwork : Fetcher.Factory<Uri> {
    val asked = mutableListOf<String>()
    var online = true

    override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher = Fetcher {
        asked += data.toString()

        if (!online) throw IOException("offline")

        SourceFetchResult(ImageSource(Buffer().write(IMAGE), FileSystem.SYSTEM), "image/jpeg", DataSource.NETWORK)
    }
}

private fun FetchResult?.bytes(): ByteArray = (this as SourceFetchResult).source.use { it.source().readByteArray() }

/** The covers of the library, kept apart from the images of the browses as Mihon keeps its library's. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class LibraryCoverFetcherTest {
    @get:Rule val folder = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val network = FakeNetwork()
    private val loader = ImageLoader.Builder(context).components { add(network) }.diskCache(null).build()
    private val covers by lazy {
        DiskCache.Builder().directory(folder.root.toOkioPath()).maxSizeBytes(COVERS_BYTES).build()
    }

    private fun fetcher() = LibraryCoverFetcher(URL, Options(context), loader, covers)

    @Test
    fun aCoverOfTheLibraryIsDownloadedOnceThenReadFromItsOwnCacheEvenOffline() = runTest {
        val first = fetcher().fetch()

        assertEquals(DataSource.NETWORK, (first as SourceFetchResult).dataSource)
        assertArrayEquals(IMAGE, first.bytes())

        network.online = false

        val second = fetcher().fetch()

        assertEquals(DataSource.DISK, (second as SourceFetchResult).dataSource)
        assertArrayEquals(IMAGE, second.bytes())
        assertEquals(listOf(URL), network.asked)
    }

    @Test
    fun aCoverOfTheLibraryHasTheKeyOfItsAddressSoTheCachesOfTheOtherScreensFindIt() {
        assertEquals(URL, LibraryCoverKeyer().key(LibraryCoverImage(URL), Options(context)))
    }
}
