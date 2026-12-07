package com.novelrealm.baselineprofile.reading

import com.novelrealm.baselineprofile.journey.JourneyRule
import com.novelrealm.baselineprofile.journey.READER_NOVEL
import com.novelrealm.baselineprofile.journey.openChapter
import com.novelrealm.baselineprofile.journey.openReaderNovel
import com.novelrealm.baselineprofile.journey.signInOnce
import com.novelrealm.baselineprofile.screen.COMMENTS_NOVEL
import com.novelrealm.baselineprofile.screen.browseHistory
import com.novelrealm.baselineprofile.screen.browseLibraryOptions
import com.novelrealm.baselineprofile.screen.browseLibrarySettings
import com.novelrealm.baselineprofile.screen.browseLibraryTabs
import com.novelrealm.baselineprofile.screen.browsePassageComments
import com.novelrealm.baselineprofile.screen.browseReaderSettings
import com.novelrealm.baselineprofile.screen.browseSearch
import com.novelrealm.baselineprofile.screen.browseSettingsSheet
import com.novelrealm.baselineprofile.screen.closeReviews
import com.novelrealm.baselineprofile.screen.draftReview
import com.novelrealm.baselineprofile.screen.editCategories
import com.novelrealm.baselineprofile.screen.filterByGenre
import com.novelrealm.baselineprofile.screen.journey
import com.novelrealm.baselineprofile.screen.lookUpGenre
import com.novelrealm.baselineprofile.screen.openDownloadQueue
import com.novelrealm.baselineprofile.screen.openExplore
import com.novelrealm.baselineprofile.screen.openFirstChapter
import com.novelrealm.baselineprofile.screen.openHistory
import com.novelrealm.baselineprofile.screen.openNovel
import com.novelrealm.baselineprofile.screen.openReviews
import com.novelrealm.baselineprofile.screen.openSettings
import com.novelrealm.baselineprofile.screen.quotePassage
import com.novelrealm.baselineprofile.screen.scrollCatalog
import com.novelrealm.baselineprofile.screen.scrollChapters
import com.novelrealm.baselineprofile.screen.selectChapters
import com.novelrealm.baselineprofile.screen.selectInLibrary
import com.novelrealm.baselineprofile.screen.turnPages
import org.junit.Before
import org.junit.Rule
import org.junit.Test

// One journey per screen of the library and the reading, each a smoke test as well: a screen that fails to show its
// content fails the journey. None writes to the server beyond the reading position that opening a chapter records.

/** The library tab, its categories, its selection and options, the categories screen, Recents and the settings. */
class LibraryScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun libraryTabs() = benchmark.journey(setup = {}) { device.browseLibraryTabs() }

    @Test
    fun librarySelection() = benchmark.journey(setup = {}) { device.selectInLibrary() }

    @Test
    fun libraryOptions() = benchmark.journey(setup = {}) { device.browseLibraryOptions() }

    @Test
    fun libraryCategories() = benchmark.journey(setup = {}) { device.editCategories() }

    @Test
    fun recentsHistory() = benchmark.journey(setup = {}) {
        device.openHistory()
        device.browseHistory()
    }

    @Test
    fun librarySettings() = benchmark.journey(setup = { device.openSettings() }) { device.browseLibrarySettings() }

    @Test
    fun downloadQueue() = benchmark.journey(setup = { device.openSettings() }) { device.openDownloadQueue() }
}

/** The catalog of Explorer: its opening apart from its scrolling, its search, its genre filter, and a lookup. */
class ExploreScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openExplore() = benchmark.journey(setup = {}) { device.openExplore() }

    @Test
    fun scrollExplore() = benchmark.journey(setup = { device.openExplore() }) { device.scrollCatalog() }

    @Test
    fun searchCatalog() = benchmark.journey(setup = { device.openExplore() }) { device.browseSearch() }

    @Test
    fun filterByGenre() = benchmark.journey(setup = { device.openExplore() }) { device.filterByGenre() }

    @Test
    fun lookUpGenre() = benchmark.journey(setup = { device.openReaderNovel() }) { device.lookUpGenre() }
}

/** The novel page: its opening apart from the scrolling of its chapters, their selection, and its reviews. */
class NovelScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openNovel() = benchmark.journey(setup = {}) { device.openNovel(READER_NOVEL) }

    @Test
    fun scrollChapters() = benchmark.journey(setup = { device.openReaderNovel() }) { device.scrollChapters() }

    @Test
    fun selectChapters() = benchmark.journey(setup = { device.openReaderNovel() }) { device.selectChapters() }

    @Test
    fun reviews() = benchmark.journey(setup = { device.openReaderNovel() }) {
        device.openReviews()
        device.closeReviews()
    }

    @Test
    fun draftReview() = benchmark.journey(setup = {
        device.openReaderNovel()
        device.openReviews()
    }) { device.draftReview() }
}

/** The reader: its opening apart from its scrolling, the turn of a page, its settings, comments and quotes. */
class ReaderScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openReader() = benchmark.journey(setup = { device.openReaderNovel() }) { device.openChapter() }

    @Test
    fun turnPages() = benchmark.journey(setup = {
        device.openReaderNovel()
        device.openChapter()
    }) { device.turnPages() }

    @Test
    fun readerSettingsSheet() = benchmark.journey(setup = {
        device.openReaderNovel()
        device.openChapter()
    }) { device.browseSettingsSheet() }

    @Test
    fun readerSettingsScreen() = benchmark.journey(setup = { device.openSettings() }) { device.browseReaderSettings() }

    @Test
    fun passageComments() = benchmark.journey(setup = {
        device.openNovel(COMMENTS_NOVEL)
        device.openFirstChapter()
    }) { device.browsePassageComments() }

    @Test
    fun quotePassage() = benchmark.journey(setup = {
        device.openNovel(COMMENTS_NOVEL)
        device.openFirstChapter()
    }) { device.quotePassage() }
}
