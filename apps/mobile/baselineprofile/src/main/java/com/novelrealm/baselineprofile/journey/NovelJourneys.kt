package com.novelrealm.baselineprofile.journey

import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice

private const val READER_FLINGS = 4

/** Waits for the resume bar of a novel page, which shows once its chapters and the reading position have loaded. */
fun UiDevice.awaitNovelPage() {
    await(NOVEL_RESUME, "the resume bar of the novel page")
}

/** Opens the page of [READER_NOVEL] through the search of Explorer, which finds it in the library or out of it. */
fun UiDevice.openReaderNovel() {
    clickUntil(SEARCH_BUTTON, "the search of Explorer") { tab(EXPLORE_TAB) }
    clickUntil(TEXT_FIELD, "the search field") { findObject(SEARCH_BUTTON) }.text = READER_NOVEL

    // The title of a cover, not the clickable title of the novel page, nor the text of the search field.
    val cover = By.clazz("android.widget.TextView").text(READER_NOVEL).clickable(false)

    clickUntil(NOVEL_RESUME, "the page of $READER_NOVEL") { findObject(cover) }
}

fun UiDevice.openChapter() {
    clickUntil(READER_TEXT, "the text of the chapter") { findObject(NOVEL_RESUME) }
}

fun UiDevice.scrollChapter() {
    val text = mainScrollable("the text of the chapter")

    repeat(READER_FLINGS) { text.fling(Direction.DOWN) }
    repeat(READER_FLINGS) { text.fling(Direction.UP) }
}
