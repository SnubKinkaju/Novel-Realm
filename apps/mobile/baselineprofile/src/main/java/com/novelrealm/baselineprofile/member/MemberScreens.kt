package com.novelrealm.baselineprofile.member

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.CONTENT_TIMEOUT_MS
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.poll

private val DIALOG_CANCEL: BySelector = By.text("Annuler")

private const val FLINGS = 3
private const val ARRIVAL_TIMEOUT_MS = 2_000L

/** A row this low may sit under the navigation bar or the bottom bar: the list is scrolled first, if it can be. */
private const val REACHABLE_HEIGHT = 0.85f
private const val SCROLL_PERCENT = 0.5f

internal fun UiDevice.enter(target: BySelector, arrival: BySelector, what: String): UiObject2 =
    clickUntil(arrival, what) { reachable(target) }

private fun UiDevice.reachable(target: BySelector): UiObject2? {
    val found = findObject(target)

    if (found != null && found.visibleBounds.bottom < displayHeight * REACHABLE_HEIGHT) return found

    val scrolls = largestScrollable()?.scroll(Direction.DOWN, SCROLL_PERCENT) ?: false

    return found.takeUnless { scrolls }
}

/**
 * Presses back until [arrival] shows: a first press may only close the keyboard or a dialog. A press too many would
 * leave the app, so [arrival] must be what the last press reveals.
 */
internal fun UiDevice.backTo(arrival: BySelector, what: String): UiObject2 = poll(what) {
    pressBack()
    wait(Until.findObject(arrival), ARRIVAL_TIMEOUT_MS)
}

/**
 * The list is found again before each fling: a collapsing header grows it as it scrolls. A header taller than the
 * screen, as a profile's with favourite novels or in a large font, pushes the list off the screen once it is flung
 * back to its top: when [mayLeave], the flings back stop there.
 */
internal fun UiDevice.flingThrough(what: String, first: Direction = Direction.DOWN, mayLeave: Boolean = false) {
    val back = if (first == Direction.DOWN) Direction.UP else Direction.DOWN

    repeat(FLINGS) { scrollableOf(what).fling(first) }
    repeat(FLINGS) {
        val list = if (mayLeave) largestScrollable() else scrollableOf(what)

        list?.fling(back) ?: return
    }
}

private fun UiDevice.scrollableOf(what: String): UiObject2 = poll(what) { largestScrollable() }

/** A pager may come first, as tall as the list of its page: a vertical swipe across it reaches the list. */
private fun UiDevice.largestScrollable(): UiObject2? =
    findObjects(By.scrollable(true)).maxByOrNull { it.visibleBounds.height() }

/** The screen stays under the dialog, so the dialog's own button tells that it has closed. */
internal fun UiDevice.peekChoice(row: BySelector, what: String) {
    enter(row, DIALOG_CANCEL, "the choice of $what")
    pressBack()
    check(wait(Until.gone(DIALOG_CANCEL), CONTENT_TIMEOUT_MS)) { "The choice of $what did not close" }
}
