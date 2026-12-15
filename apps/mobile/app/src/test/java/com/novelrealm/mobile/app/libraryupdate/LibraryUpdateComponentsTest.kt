package com.novelrealm.mobile.app.libraryupdate

import android.content.Context
import com.novelrealm.mobile.core.data.library.FakeLibraryNewsApi
import com.novelrealm.mobile.core.data.library.refresh.EditionSiteCheck
import com.novelrealm.mobile.core.data.library.refresh.LibraryRefreshRepository
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateRequestStore
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettingsStore
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateStore
import com.novelrealm.mobile.core.data.library.refresh.UpdateDevice
import com.novelrealm.mobile.core.data.source.sheet.NoSheetReporter
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class LibraryUpdateComponentsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val marked = mutableListOf<Pair<Long, List<Long>>>()
    private val downloads = mutableListOf<Triple<Long, List<Long>, Boolean>>()

    private fun TestScope.components(): LibraryUpdateComponents {
        val io = UnconfinedTestDispatcher(testScheduler)
        val settings = LibraryUpdateSettingsStore(InMemorySharedPreferences())
        val refresh = LibraryRefreshRepository(FakeLibraryNewsApi(), EditionSiteCheck({ null }, NoSheetReporter,
            Clock.systemUTC().zone), LibraryUpdateStore({ folder.root }, io), settings,
            UpdateDevice({ null }, Clock.systemUTC(), io))
        val sources = LibraryUpdateSources(refresh, LibraryUpdateRequestStore(), settings,
            { novelId, ids, asked -> downloads += Triple(novelId, ids, asked) }) { novelId, ids ->
            marked += novelId to ids
        }

        return LibraryUpdateComponents(context, sources, backgroundScope)
    }

    @Test
    fun theButtonsOfANotificationMarkReadOrDownloadTheChaptersItFound() = runTest(UnconfinedTestDispatcher()) {
        val components = components()

        components.onAction(LibraryUpdateAction.MarkRead(4, listOf(41, 42)))
        components.onAction(LibraryUpdateAction.Download(5, listOf(51)))

        assertEquals(listOf(4L to listOf(41L, 42L)), marked)
        assertEquals(listOf(Triple(5L, listOf(51L), true)), downloads)
    }
}
