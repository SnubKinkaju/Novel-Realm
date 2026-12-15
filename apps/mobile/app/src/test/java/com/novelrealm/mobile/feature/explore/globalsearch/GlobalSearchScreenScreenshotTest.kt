package com.novelrealm.mobile.feature.explore.globalsearch

import androidx.compose.runtime.mutableStateOf
import com.novelrealm.mobile.core.data.sheetreport.KnownNovel
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import com.novelrealm.mobile.feature.explore.shelving.BrowseLibraryUiState
import com.novelrealm.mobile.feature.explore.shelving.BrowseMembership
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import java.io.IOException
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The global search: a row of covers per source, a source still searching, one that failed, one with nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class GlobalSearchScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()

    @Test
    fun eachSourceShowsWhatItsSearchFound() {
        val novels = listOf("La Mer des brumes", "Marées d’automne", "Le Phare", "Sel et sable")
            .mapIndexed { index, title -> SNovel("/novels/$index", title, thumbnailUrl = "cover-$index") }
        val state = GlobalSearchUiState(searchQuery = "mer", items = listOf(
            SourceSearch(SourceEntry(1, "Brumes et Lanternes", "fr", true, pinned = true),
                SearchItemResult.Success(novels)),
            SourceSearch(SourceEntry(2, "Lumière Nocturne", "fr", true, pinned = true), SearchItemResult.Loading),
            SourceSearch(SourceEntry(3, "Tidewater Tales", "en", true, pinned = true),
                SearchItemResult.Error(IOException("offline"))),
            SourceSearch(SourceEntry(4, "Polyglotte", "all", false, pinned = true),
                SearchItemResult.Success(emptyList())),
        ))

        val library = BrowseLibraryUiState(ids = setOf(2L), known = mapOf(
            SourcePage(1, "/novels/0") to KnownNovel(1, 10, averageRating = 4.2, ratingCount = 3, readerCount = 12),
            SourcePage(1, "/novels/1") to KnownNovel(2, 20),
        ))

        val membership = BrowseMembership(mutableStateOf(library)) {}
        val links = GlobalSearchLinks(GlobalSearchNavigation({}, { _, _, _ -> }, { _, _ -> }), membership)

        screenshots.capture("global-search") {
            GlobalSearchContent(state, links, {})
        }
    }
}
