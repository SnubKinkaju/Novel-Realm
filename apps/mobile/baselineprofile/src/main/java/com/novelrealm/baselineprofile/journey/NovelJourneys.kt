package com.novelrealm.baselineprofile.journey

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice

private const val READER_FLINGS = 4

/** Waits for the resume bar of a novel page, which shows once its chapters and the reading position have loaded. */
fun UiDevice.awaitNovelPage() {
    await(NOVEL_RESUME, "the resume bar of the novel page")
}

/** Opens the page of [READER_NOVEL] through the search of Explorer, which finds it in the library or out of it. */
fun UiDevice.openReaderNovel() {
    openExploreTab()
    searchExplore(READER_NOVEL)
    clickUntil(NOVEL_RESUME, "the page of $READER_NOVEL") { findObject(exploreCover(READER_NOVEL)) }
}

/**
 * Opens the Explorer tab and waits for its listings, which Explorer alone shows: the search button of the library
 * would answer for a tab that did not change, and a touch lost on the tab would not be tried again.
 */
fun UiDevice.openExploreTab() {
    clickUntil(CATALOG_HEADER, "the Explorer tab") { tab(EXPLORE_TAB) }
}

/** From the catalog of Explorer, opens its search, which its tabs of results show, and types [title] in it. */
fun UiDevice.searchExplore(title: String) {
    clickUntil(NOVELS_TAB, "the search of Explorer") { findObject(SEARCH_BUTTON) }
    await(TEXT_FIELD, "the search field").text = title
}

/** The title of a cover, not the clickable title of a novel page, nor the text of a search field. */
fun exploreCover(title: String): BySelector = By.clazz("android.widget.TextView").text(title).clickable(false)

fun UiDevice.openChapter() {
    clickUntil(READER_TEXT, "the text of the chapter") { findObject(NOVEL_RESUME) }
}

fun UiDevice.scrollChapter() {
    val text = mainScrollable("the text of the chapter")

    repeat(READER_FLINGS) { text.fling(Direction.DOWN) }
    repeat(READER_FLINGS) { text.fling(Direction.UP) }
}
