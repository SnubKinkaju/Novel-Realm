package com.novelrealm.mobile.feature.library.overview

import androidx.compose.ui.test.hasText
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.core.data.download.noDownloads
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.NoLibrarySnapshots
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateRequestStore
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.feature.library.download.LibraryDownloadViewModel
import com.novelrealm.mobile.feature.library.update.LibraryUpdateViewModel
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The library on its first shelf: the grid of covers, their unread counts and the tabs of the shelves. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class LibraryScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()
    @get:Rule val folder = TemporaryFolder()

    private val titles = listOf("Les Marées d’Ardent", "La Cité de verre", "Le Sommet rouge", "La Forêt des veilleurs",
        "Le Palais des cendres", "La Grande Vague")

    private val api = LibraryScreenApiStub().apply {
        summary = ShelfSummaryResponse(allCount = 6, categories = listOf(ShelfRowResponse(4, 1, "En cours", 0),
            ShelfRowResponse(2, 2, "À relire", 1)), shelfVersion = "order", uncategorizedCount = 0,
            unreadChapters = 31)
        pages = listOf(titles.mapIndexed { index, title ->
            val id = index + 1L

            LibraryItemResponse(addedAt = "2024-10-0${index + 1}T10:00:00Z", categoryIds = listOf(1),
                membershipVersion = "member", novel = followedNovel(id, title).copy(coverImageUrl = "cover-$id"),
                readChapters = id * 2, status = ReadingStatus.READING, totalChapters = id * 2 + index * 3)
        })
    }

    @Test
    fun theFirstShelfShowsItsCovers() {
        val browse = LibraryBrowseRepository(api, api, api, api::resume)
        val library = LibraryViewModel(browse, ShelfFilingRepository(api, api, api, FakeCategoryApi()),
            LibraryDisplayStore(InMemorySharedPreferences()), NoLibrarySnapshots,
            LibraryRepository(FakeLibraryEntryApi()), ProgressRepository(FakeChapterProgressApi()))
        val downloads = LibraryDownloadViewModel(noDownloads(folder.root, Dispatchers.Main,
            CoroutineScope(Dispatchers.Main)), DownloadSettingsStore(InMemorySharedPreferences()))

        screenshots.provide(LibraryViewModel::class.java, library)
        screenshots.provide(LibraryDownloadViewModel::class.java, downloads)
        screenshots.provide(LibraryUpdateViewModel::class.java, LibraryUpdateViewModel(LibraryUpdateRequestStore()))

        screenshots.capture("library", { screenshots.compose.onAllNodes(hasText(titles.first()))
            .fetchSemanticsNodes().isNotEmpty() }) {
            LibraryScreen(LibraryNavigation({}, { _, _ -> }, {}, {}), unreadNotifications = 0)
        }
    }
}
