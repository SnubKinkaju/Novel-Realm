package com.novelrealm.mobile.core.data.startup

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class AppFoldersTest {

    /** A context that counts how often its folders are asked, each ask being a look at the disk. */
    private class CountingContext(base: Context) : ContextWrapper(base) {
        var asks = 0

        override fun getFilesDir(): File = super.getFilesDir().also { asks++ }

        override fun getCacheDir(): File = super.getCacheDir().also { asks++ }

        override fun getNoBackupFilesDir(): File = super.getNoBackupFilesDir().also { asks++ }
    }

    @Test
    fun eachFolderIsAskedOfAndroidOnceWhateverTheUses() {
        val context = CountingContext(ApplicationProvider.getApplicationContext())
        val folders = AppFolders(context)

        folders.resolve()
        repeat(3) { listOf(folders.files, folders.cache, folders.noBackup) }

        assertEquals(3, context.asks)
        assertEquals(listOf(context.filesDir, context.cacheDir, context.noBackupFilesDir),
            listOf(folders.files, folders.cache, folders.noBackup))
    }
}
