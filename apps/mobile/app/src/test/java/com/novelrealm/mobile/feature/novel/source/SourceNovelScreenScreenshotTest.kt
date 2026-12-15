package com.novelrealm.mobile.feature.novel.source

import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The page of a novel read on its site: its header, the actions that report it, its genres and its chapters. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class SourceNovelScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()

    @Test
    fun theSiteGivesTheDetailsAndTheChapters() {
        val novel = SNovel("/novels/la-mer-des-brumes", "La Mer des brumes", thumbnailUrl = "cover-1",
            author = "Iris Valen", status = SNovel.Status.ONGOING,
            description = "Une cartographe suit les phares éteints d’une côte que les cartes ont oubliée.",
            genres = listOf("Fantasy", "Aventure", "Mystère"))
        val published = Instant.parse("2024-10-02T09:00:00Z").toEpochMilli()
        val chapters = (12 downTo 8).map { SChapter("/novels/la-mer-des-brumes/$it", "Chapitre $it", it.toFloat(),
            dateUpload = published) }
        val state = SourceNovelUiState(novel, sourceName = "Brumes et Lanternes", detailsLoading = false,
            chapters = chapters, chaptersLoading = false, webUrl = "https://brumes.example.org${novel.url}")

        screenshots.capture("source-novel") {
            SourceNovelContent(state, SourceNovelNavigation({}, {}, {}, { _, _ -> }, {}), {})
        }
    }
}
