package com.novelrealm.baselineprofile.journey

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

private const val SOURCE_SHOWN_MS = 3_000L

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
