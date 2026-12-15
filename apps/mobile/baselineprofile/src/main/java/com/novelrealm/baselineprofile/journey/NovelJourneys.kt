package com.novelrealm.baselineprofile.journey

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

private const val READER_FLINGS = 4
private const val SOURCE_SHOWN_MS = 3_000L
private val TAB_LABEL: Pattern = Pattern.compile("(?s).+")

/**
 * Waits for the chapters of a novel page: its resume bar, which shows once the chapters and the reading position have
 * loaded, or the count of its chapters for a novel read to its end, whose page shows no resume bar.
 */
fun UiDevice.awaitNovelPage() {
    pollOnScreen("the chapters of the novel page") { findObject(NOVEL_RESUME) ?: findObject(NOVEL_CHAPTERS) }
}

/** Opens the page of [READER_NOVEL] from the library of the account. */
fun UiDevice.openReaderNovel() = openLibraryNovel(READER_NOVEL)

/**
 * Opens the page of the novel [title] from the library, on the first of its category tabs that shows its cover: the
 * journeys read what the account keeps, which needs no site, and the page opens from the server as a member opens it.
 * Each tab is opened once, the row scrolled sideways for those out of sight.
 */
fun UiDevice.openLibraryNovel(title: String) {
    val cover = By.longClickable(true).hasDescendant(By.text(title))
    val opened = mutableSetOf<String>()

    clickUntil(NOVEL_RESUME, "the page of $title in the library") {
        libraryTitle()?.let { findObject(cover) ?: null.also { openOtherTab(opened) } }
    }
}

/** Opens the first category tab not in [opened], or scrolls the row sideways when it shows none. */
private fun UiDevice.openOtherTab(opened: MutableSet<String>) {
    val row = libraryTabRow() ?: return
    val tab = row.findObjects(By.clickable(true))
        .firstNotNullOfOrNull { tab -> tab.findObject(By.text(TAB_LABEL))?.text?.takeIf { it !in opened }?.to(tab) }

    if (tab == null) {
        row.scroll(Direction.RIGHT, 1f)
    } else {
        opened += tab.first
        tab.second.click()
    }
}

/**
 * Opens the Explorer tab on its sources, the extension of [BENCHMARK_SOURCE] added first when the sources do not list
 * it: a phone the journeys run on for the first time has none.
 */
fun UiDevice.openSources() {
    clickUntil(EXPLORE_TABS, "the Explorer tab") { tab(EXPLORE_TAB) }
    findObject(SOURCES_TAB)?.click()

    if (!wait(Until.hasObject(SOURCE_ROW), SOURCE_SHOWN_MS)) addSource()
}

/** From the sources, opens the browse of [BENCHMARK_SOURCE] on its popular novels. */
fun UiDevice.openSource() {
    clickUntil(BROWSE_LISTING, "the browse of $BENCHMARK_SOURCE") { findObject(SOURCE_ROW) }
}

/** From the browse of a source, searches it for [title] and waits for its cover in the results. */
fun UiDevice.searchSource(title: String) {
    clickUntil(TEXT_FIELD, "the search of the source") { findObject(SEARCH_BUTTON) }.text = title
    pressEnter()
    await(exploreCover(title), "$title in the results")
}

/** Adds the extension of [BENCHMARK_SOURCE] from the Extensions tab, then comes back to the sources. */
private fun UiDevice.addSource() {
    clickUntil(EXTENSION_ADD, "the extensions") { findObject(EXTENSIONS_TAB) }
    findObjects(By.hasDescendant(SOURCE_ROW).hasDescendant(EXTENSION_ADD))
        .minByOrNull { it.visibleBounds.height() }
        ?.findObject(EXTENSION_ADD)
        ?.click()
    clickUntil(SOURCE_ROW, "the source $BENCHMARK_SOURCE") { findObject(SOURCES_TAB) }
}

/** The title of a cover, not the clickable title of a novel page, nor the text of a search field. */
fun exploreCover(title: String): BySelector = By.clazz("android.widget.TextView").text(title).clickable(false)

fun UiDevice.openChapter() {
    clickUntil(READER_TEXT, "the text of the chapter") { findObject(NOVEL_RESUME) }
}

fun UiDevice.scrollChapter() {
    listOf(Direction.DOWN, Direction.UP).forEach { direction ->
        repeat(READER_FLINGS) { flingMain("the text of the chapter", direction) }
    }
}
