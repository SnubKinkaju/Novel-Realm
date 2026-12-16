package com.novelrealm.mobile.core.data.synccover

import android.net.Uri
import com.novelrealm.mobile.core.data.quotecard.CardMediaRepository
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.io.File
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 7, 7)

/** The image a member picks goes to the sync as it is when the server keeps it so. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], application = ScreenshotApplication::class)
class PickedCoverTest {

    private val io = UnconfinedTestDispatcher()

    @get:Rule
    val folder = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()

    private val picked = PickedCover(context, CardMediaRepository(context, io), io)

    @Test
    fun aJpegTheServerKeepsIsTakenAsItIsSoThatItHashesTheSameEverywhere() = runTest {
        val file = folder.newFile("cover.jpg").apply { writeBytes(JPEG) }

        assertArrayEquals(JPEG, picked.bytes(Uri.fromFile(file)))
    }

    @Test
    fun anImageThatCannotBeReadIsNone() = runTest {
        assertNull(picked.bytes(Uri.fromFile(File(folder.root, "missing.jpg"))))
    }
}
