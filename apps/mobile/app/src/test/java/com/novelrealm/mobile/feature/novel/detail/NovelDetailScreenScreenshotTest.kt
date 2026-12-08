package com.novelrealm.mobile.feature.novel.detail

import androidx.compose.ui.test.hasText
import com.novelrealm.client.model.GenreResponse
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ResumeChapter
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.FakeGenreApi
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.catalog.novelResponse
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.core.data.download.noDownloads
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository
import com.novelrealm.mobile.core.data.reading.ChapterGestureStore
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FakeNovelReadingApi
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.reading.chapterProgress
import com.novelrealm.mobile.feature.novel.download.NovelDownloadViewModel
import com.novelrealm.mobile.feature.novel.library.NovelLibraryViewModel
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

private const val NOVEL = 1L
private const val READ = 3

/** The page of a novel in the library, read up to its third chapter: its header, its resume button and its chapters. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class NovelDetailScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()
    @get:Rule val folder = TemporaryFolder()

    private val novel = novelDetailResponse(NOVEL, "Les Marées d’Ardent").copy(author = "Iris Valen",
        averageRating = 4.3, coverImageUrl = "cover", createdAt = "2024-03-14T10:00:00Z", ratingCount = 86,
        description = "Sur les quais d’Ardent, les lanternes de la tour s’éteignent une à une. Maëlle, greffière du " +
            "port, est la seule à tenir le compte des nuits.",
        genres = listOf(GenreResponse(1, "Fantasy"), GenreResponse(2, "Mystère")))

    private val chapters = listOf("Le registre", "La passe nord", "Le retour", "Les lanternes", "La barque",
        "Le ponton").mapIndexed { index, title ->
        chapterResponse(index + 1L, NOVEL, index + 1, title).copy(createdAt = "2024-0${index + 3}-14T10:00:00Z")
    }

    @Test
    fun aNovelOfTheLibraryShowsWhereTheReaderStopped() {
        val progress = FakeChapterProgressApi().apply {
            onNovelProgress = { chapters.take(READ).map { chapter -> chapterProgress(chapter.id, read = true) } }
        }

        val reading = FakeNovelReadingApi().apply {
            onResume = { NovelResumeResponse(null, ResumeMode.RESUME, READ, ResumeChapter(READ + 1L, READ + 1, 0),
                chapters.size) }
        }

        val page = NovelDetailViewModel(NOVEL, NovelReadingRepository(reading),
            NovelRepository(FakeNovelApi().apply { onFindById = { novel } }, FakeGenreApi()),
            ChapterRepository(FakeChapterApi().apply {
                onFindAllByNovel = { chapters }
                onFindById = { id -> chapterDetailResponse(chapters.first { it.id == id }) }
            }),
            ChapterGestureStore(InMemorySharedPreferences()),
            ChapterActivityRepository(ProgressRepository(progress), FavoriteRepository(FakeChapterFavoriteApi())))

        screenshots.provide(NovelDownloadViewModel::class.java, NovelDownloadViewModel(NOVEL,
            noDownloads(folder.root, Dispatchers.Main, CoroutineScope(Dispatchers.Main)),
            DownloadSettingsStore(InMemorySharedPreferences())))

        screenshots.capture("novel", { screenshots.compose.onAllNodes(hasText(chapters.first().title, substring = true))
            .fetchSemanticsNodes().isNotEmpty() }) {
            NovelDetailScreen(NovelDetailNavigation({}, { _, _, _ -> }, { _, _ -> }, { _, _ -> }), viewModel = page,
                libraryViewModel = library())
        }
    }

    private fun library(): NovelLibraryViewModel {
        val api = LibraryScreenApiStub().apply {
            restored = LibraryItemResponse(addedAt = "2024-03-20T10:00:00Z", categoryIds = emptyList(),
                membershipVersion = "member", novel = novelResponse(NOVEL, novel.title), readChapters = READ.toLong(),
                status = ReadingStatus.READING, totalChapters = chapters.size.toLong())
        }

        val entries = FakeLibraryEntryApi().apply {
            onList = { listOf(libraryEntry(novelResponse(NOVEL, novel.title), ReadingStatus.READING)) }
        }

        return NovelLibraryViewModel(NOVEL, LibraryRepository(entries), ShelfFilingRepository(api, api, api,
            FakeCategoryApi()), LibraryBrowseRepository(api, api, api, api::resume))
    }
}
