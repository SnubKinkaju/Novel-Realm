package com.novelrealm.baselineprofile.reading

import com.novelrealm.baselineprofile.journey.JourneyRule
import com.novelrealm.baselineprofile.journey.DataSection
import com.novelrealm.baselineprofile.journey.OpeningSection
import com.novelrealm.baselineprofile.journey.openSources
import com.novelrealm.baselineprofile.journey.openingMetrics
import com.novelrealm.baselineprofile.journey.signInOnce
import com.novelrealm.baselineprofile.screen.browseReaderSettings
import com.novelrealm.baselineprofile.screen.browseSearch
import com.novelrealm.baselineprofile.screen.globalSearch
import com.novelrealm.baselineprofile.screen.journey
import com.novelrealm.baselineprofile.screen.openHistory
import com.novelrealm.baselineprofile.screen.openLibrary
import com.novelrealm.baselineprofile.screen.openMigrate
import com.novelrealm.baselineprofile.screen.openSeedNovel
import com.novelrealm.baselineprofile.screen.openSeedShelf
import com.novelrealm.baselineprofile.screen.openSettings
import com.novelrealm.baselineprofile.screen.openSourceBrowse
import com.novelrealm.baselineprofile.screen.pinSource
import com.novelrealm.baselineprofile.screen.resumeFromHistory
import com.novelrealm.baselineprofile.screen.resumeNovel
import com.novelrealm.baselineprofile.screen.scrollBrowse
import com.novelrealm.baselineprofile.screen.scrollChapters
import com.novelrealm.baselineprofile.screen.scrollLibrary
import com.novelrealm.baselineprofile.screen.scrollText
import org.junit.Before
import org.junit.Rule
import org.junit.Test

// One journey per screen of reading, each a smoke test as well: a screen that fails to show its content fails the
// journey. The library, the novel page, the reader and History read the library the seed made up in the phone's
// database (journey/SignIn.kt), so none of them waits on a site or the server; none writes to the server. The browse
// and the searches of Explorer ask the site of their source.

/** The library: the tab from another one, and its grid of covers. */
class LibraryScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openLibrary() = benchmark.journey(setup = { device.openHistory() }) { device.openLibrary() }

    @Test
    fun scrollLibrary() = benchmark.journey(setup = { device.openSeedShelf() }) { device.scrollLibrary() }
}

/** The novel page of a novel of the library, from its cover, apart from the scrolling of its chapters. */
class NovelScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openNovel() = benchmark.journey(setup = { device.openSeedShelf() },
        openingMetrics(OpeningSection.Novel, DataSection.NovelFirst)) { device.openSeedNovel() }

    @Test
    fun scrollChapters() = benchmark.journey(setup = {
        device.openSeedShelf()
        device.openSeedNovel()
    }) { device.scrollChapters() }
}

/** The reader on a downloaded chapter, from the novel page and from History, its text, and its settings. */
class ReaderScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openReader() = benchmark.journey(setup = {
        device.openSeedShelf()
        device.openSeedNovel()
    }, openingMetrics(OpeningSection.Reader, DataSection.ReaderFirst)) { device.resumeNovel() }

    @Test
    fun scrollReader() = benchmark.journey(setup = {
        device.openSeedShelf()
        device.openSeedNovel()
        device.resumeNovel()
    }) { device.scrollText() }

    @Test
    fun readerSettingsScreen() = benchmark.journey(setup = { device.openSettings() }) { device.browseReaderSettings() }
}

/** History, the second page of the Recents tab, and the chapter it resumes. */
class HistoryScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openHistory() =
        benchmark.journey(setup = {}, openingMetrics(null, DataSection.HistoryFirst)) { device.openHistory() }

    @Test
    fun resumeFromHistory() =
        benchmark.journey(setup = { device.openHistory() }, openingMetrics(OpeningSection.Reader)) {
            device.resumeFromHistory()
        }
}

/** Explorer: its sources, the sources of the library to migrate from, a browse apart from its scrolling, searches. */
class ExploreScreenJourneys {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openSources() = benchmark.journey(setup = {}) { device.openSources() }

    @Test
    fun openMigrate() = benchmark.journey(setup = {}) { device.openMigrate() }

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
}
