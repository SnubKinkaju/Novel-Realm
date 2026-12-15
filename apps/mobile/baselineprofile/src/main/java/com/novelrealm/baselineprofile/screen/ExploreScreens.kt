package com.novelrealm.baselineprofile.screen

import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import com.novelrealm.baselineprofile.journey.BENCHMARK_SOURCE
import com.novelrealm.baselineprofile.journey.NOVEL_CHAPTERS
import com.novelrealm.baselineprofile.journey.NOVEL_PAGE
import com.novelrealm.baselineprofile.journey.SOURCE_ROW
import com.novelrealm.baselineprofile.journey.READER_NOVEL
import com.novelrealm.baselineprofile.journey.TEXT_FIELD
import com.novelrealm.baselineprofile.journey.await
import com.novelrealm.baselineprofile.journey.backTo
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.exploreCover
import com.novelrealm.baselineprofile.journey.mainScrollable
import com.novelrealm.baselineprofile.journey.openLibraryNovel
import com.novelrealm.baselineprofile.journey.openSource
import com.novelrealm.baselineprofile.journey.openSources
import com.novelrealm.baselineprofile.journey.poll
import com.novelrealm.baselineprofile.journey.searchSource

private val GLOBAL_SEARCH = By.desc("Recherche globale")
private val PIN = By.desc("Épingler")
private val UNPIN = By.desc("Désépingler")
private val BROWSE_LISTING = By.text("Populaire")

private const val BROWSE_FLINGS = 3

/** Opens the browse of [BENCHMARK_SOURCE] on its popular novels and waits for its first cover. */
fun UiDevice.openSourceBrowse() {
    openSources()
    openSource()
    poll("a cover of the browse") { mainScrollable("the browse").findObject(By.clickable(true)) }
}

fun UiDevice.scrollBrowse() = flingBoth(BROWSE_FLINGS) { mainScrollable("the browse") }

/** Searches the source for [READER_NOVEL], then goes back to its popular novels. */
fun UiDevice.browseSearch() {
    searchSource(READER_NOVEL)
    backTo(BROWSE_LISTING, "the popular novels")
}

/**
 * From the sources, pins [BENCHMARK_SOURCE] unless it is pinned already: the global search reads the pinned sources
 * first, and a phone the journeys run on for the first time has none.
 */
fun UiDevice.pinSource() {
    clickUntil(UNPIN, "the pin of $BENCHMARK_SOURCE") {
        findObjects(By.hasDescendant(SOURCE_ROW).hasDescendant(PIN)).minByOrNull { it.visibleBounds.height() }
            ?.findObject(PIN)
    }
}

/** From the sources, searches the pinned sources for [READER_NOVEL] and waits for its cover among the results. */
fun UiDevice.globalSearch() {
    clickUntil(TEXT_FIELD, "the global search") { findObject(GLOBAL_SEARCH) }.text = READER_NOVEL
    pressEnter()
    await(exploreCover(READER_NOVEL), "$READER_NOVEL among the results")
}

/**
 * Opens the first novel of the popular ones of the source: its page from the site, or the page of the server's novel
 * when the server knows it.
 */
fun UiDevice.openSiteNovel() {
    clickUntil(NOVEL_PAGE, "the page of a novel of the source") {
        mainScrollable("the browse").findObject(By.clickable(true))
    }

    await(NOVEL_CHAPTERS, "the chapters of the novel")
}

/** Opens the page of the novel [title] from the library of the account. */
fun UiDevice.openNovel(title: String) = openLibraryNovel(title)
