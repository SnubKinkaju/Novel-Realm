package com.novelrealm.baselineprofile.journey

import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2

private const val LIBRARY_TABS_SWIPED = 3

fun UiDevice.awaitLibrary() {
    await(LIBRARY_TAB, "the library")
    firstCover()
}

fun UiDevice.openFirstNovel() {
    clickUntil(NOVEL_RESUME, "the novel page") { if (hasObject(LIBRARY_TAB)) firstCover() else null }
}

private fun UiDevice.firstCover(): UiObject2 = poll("the first cover of the library") {
    mainScrollable("the grid of the library").findObject(By.clickable(true))
}

fun UiDevice.backToLibrary() {
    pressBack()
    awaitLibrary()
}

/** Swipes through the first tabs of the library and back: a tab holds few covers, the pager does most scrolling. */
fun UiDevice.scrollLibrary() {
    repeat(LIBRARY_TABS_SWIPED) {
        flingGrid()
        mainScrollable("the library").swipe(Direction.LEFT, 1f)
        waitForIdle()
    }

    repeat(LIBRARY_TABS_SWIPED) {
        mainScrollable("the library").swipe(Direction.RIGHT, 1f)
        waitForIdle()
    }
}

private fun UiDevice.flingGrid() {
    val grid = mainScrollable("the library")

    grid.fling(Direction.DOWN)
    grid.fling(Direction.UP)
}

fun UiDevice.openProfile() {
    clickUntil(PROFILE_AVATAR, "the profile") { tab(PROFILE_TAB) }
}

fun UiDevice.openLibrary() {
    checkNotNull(tab(LIBRARY_TAB)) { "The bottom bar is not on screen" }.click()
    awaitLibrary()
}
