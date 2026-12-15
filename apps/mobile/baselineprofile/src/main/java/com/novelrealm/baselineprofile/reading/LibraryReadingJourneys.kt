package com.novelrealm.baselineprofile.reading

import com.novelrealm.baselineprofile.journey.JourneyRule
import com.novelrealm.baselineprofile.journey.OpeningSection
import com.novelrealm.baselineprofile.journey.READER_NOVEL
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.openChapter
import com.novelrealm.baselineprofile.journey.openReaderNovel
import com.novelrealm.baselineprofile.journey.openSources
import com.novelrealm.baselineprofile.journey.openingMetrics
import com.novelrealm.baselineprofile.journey.signInOnce
import com.novelrealm.baselineprofile.screen.COMMENTS_NOVEL
import com.novelrealm.baselineprofile.screen.ReadingPlace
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
import com.novelrealm.baselineprofile.screen.globalSearch
import com.novelrealm.baselineprofile.screen.journey
import com.novelrealm.baselineprofile.screen.openDownloadQueue
import com.novelrealm.baselineprofile.screen.openFirstChapter
import com.novelrealm.baselineprofile.screen.openHistory
import com.novelrealm.baselineprofile.screen.openNovel
import com.novelrealm.baselineprofile.screen.openReviews
import com.novelrealm.baselineprofile.screen.openSettings
import com.novelrealm.baselineprofile.screen.openSiteNovel
import com.novelrealm.baselineprofile.screen.openSourceBrowse
import com.novelrealm.baselineprofile.screen.pinSource
import com.novelrealm.baselineprofile.screen.placeReading
import com.novelrealm.baselineprofile.screen.quotePassage
import com.novelrealm.baselineprofile.screen.scrollBrowse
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

/** Explorer: its sources, the browse of a source apart from its scrolling, its search, the global search, a site. */
class ExploreScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openSources() = benchmark.journey(setup = {}) { device.openSources() }

    @Test
    fun openBrowse() = benchmark.journey(setup = { device.openSources() }) { device.openSourceBrowse() }

    @Test
    fun scrollBrowse() = benchmark.journey(setup = { device.openSourceBrowse() }) { device.scrollBrowse() }

    @Test
    fun searchSource() = benchmark.journey(setup = { device.openSourceBrowse() }) { device.browseSearch() }

    @Test
    fun globalSearch() = benchmark.journey(setup = {
        device.openSources()
        device.pinSource()
    }) { device.globalSearch() }

    @Test
    fun openSiteNovel() = benchmark.journey(setup = { device.openSourceBrowse() }, openingMetrics()) {
        device.openSiteNovel()
    }
}

/** The novel page: its opening apart from the scrolling of its chapters, their selection, and its reviews. */
class NovelScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openNovel() = benchmark.journey(setup = {}, openingMetrics(OpeningSection.Novel)) {
        device.openNovel(READER_NOVEL)
    }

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

    /** The reader opened at the top of a chapter, as « Commencer » opens it, or a chapter left at its start. */
    @Test
    fun openReaderAtTop() = openReader(ReadingPlace.Top)

    /** The reader opened where the reading stopped, the common case: the chapter laid out down to that place. */
    @Test
    fun openReaderResumed() = openReader(ReadingPlace.Saved)

    @Test
    fun turnPages() = benchmark.journey(setup = {
        device.openReaderNovel()
        device.openChapter()
    }, openingMetrics()) { device.turnPages() }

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
    }, openingMetrics()) { device.quotePassage() }

    /**
     * Opens the chapter of the resume bar of [READER_NOVEL], the reading first placed at [place] once, in a process of
     * its own, so that each measured opening stays the first of its process.
     */
    private fun openReader(place: ReadingPlace) {
        var placed = false

        benchmark.journey(setup = {
            if (!placed) {
                device.openReaderNovel()
                device.placeReading(place)
                placed = true
                killProcess()
                startActivityAndWait()
                device.awaitLibrary()
            }

            device.openReaderNovel()
        }, openingMetrics(OpeningSection.Reader)) { device.openChapter() }
    }
}
