package com.novelrealm.baselineprofile.journey

import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2

private const val LIBRARY_TABS_SWIPED = 3

/** The row of the category tabs is the short scrollable at the top of the library, above its tall grid. */
private const val TAB_ROW_SHARE = 8

fun UiDevice.awaitLibrary() {
    poll("the library") { libraryTitle() }
    firstCover()
}

/**
 * Opens the first cover of the library, then waits for the chapters of its page. A click is tried again only while
 * the library's own title shows: a click that led elsewhere, to a tab that keeps the bottom bar, is never followed by
 * another on that screen, and the page that loads is not clicked on.
 */
fun UiDevice.openFirstNovel() {
    clickUntil(NOVEL_PAGE, "the novel page") { libraryTitle()?.let { firstCover() } }
    awaitNovelPage()
}

/** A cover of the grid, which a long press selects: not the button over it that resumes the reading in the reader. */
private fun UiDevice.firstCover(): UiObject2 = poll("the first cover of the library") {
    mainScrollable("the grid of the library").findObject(By.longClickable(true))
}

/** The row of the category tabs of the library; null for a library without categories, which shows no row. */
internal fun UiDevice.libraryTabRow(): UiObject2? =
    findObjects(By.scrollable(true)).firstOrNull { it.visibleBounds.height() < displayHeight / TAB_ROW_SHARE }

fun UiDevice.backToLibrary() {
    pressBack()
    awaitLibrary()
}

/** Swipes through the first tabs of the library and back: a tab holds few covers, the pager does most scrolling. */
fun UiDevice.scrollLibrary() {
    repeat(LIBRARY_TABS_SWIPED) {
        flingGrid()
        swipeLibrary(Direction.LEFT)
    }

    repeat(LIBRARY_TABS_SWIPED) { swipeLibrary(Direction.RIGHT) }
}

/** The pager composes the page it reaches and drops the one it leaves: each gesture finds the grid again. */
private fun UiDevice.swipeLibrary(direction: Direction) {
    retrying("a swipe of the library") { mainScrollable("the library").swipe(direction, 1f) }
    waitForIdle()
}

private fun UiDevice.flingGrid() {
    flingMain("the library", Direction.DOWN)
    flingMain("the library", Direction.UP)
}

fun UiDevice.openProfile() {
    clickUntil(PROFILE_AVATAR, "the profile") { tab(PROFILE_TAB) }
}

fun UiDevice.openLibrary() {
    checkNotNull(tab(LIBRARY_TAB)) { "The bottom bar is not on screen" }.click()
    awaitLibrary()
}
