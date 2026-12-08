package com.novelrealm.baselineprofile.screen

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.Metric
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.ITERATIONS
import com.novelrealm.baselineprofile.journey.JourneyRule
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.frameMetric
import com.novelrealm.baselineprofile.journey.poll
import com.novelrealm.baselineprofile.journey.retrying

private const val BACK_PRESSES = 3
private const val BACK_ARRIVAL_MS = 3_000L

/** A sheet starts below the top of the screen, which the scrollable of a full screen does not. */
private const val SHEET_TOP_SHARE = 6

/**
 * Measures [metrics], the frames by default, of [measure], each iteration in a new process started on the library and
 * brought by [setup] to where the journey starts: the app left on a chapter would open on it again, and the first visit
 * of a screen in a process is the one whose code and shaders are cold.
 */
fun JourneyRule.journey(
    setup: MacrobenchmarkScope.() -> Unit,
    metrics: List<Metric> = listOf(frameMetric()),
    measure: MacrobenchmarkScope.() -> Unit,
) = measureRepeated(
    iterations = ITERATIONS,
    setupBlock = {
        killProcess()
        startActivityAndWait()
        device.awaitLibrary()
        setup()
    },
    metrics = metrics,
    measureBlock = measure,
)

/**
 * Presses back until [screen] shows, at most [BACK_PRESSES] times: a field may take the first press to close its
 * keyboard or its search. Each press waits for the screen first, since one press too many would leave the app.
 */
internal fun UiDevice.backTo(screen: BySelector, what: String) {
    repeat(BACK_PRESSES) {
        pressBack()

        if (wait(Until.hasObject(screen), BACK_ARRIVAL_MS)) return
    }

    error("Back did not return to $what")
}

/** The scrollable of the sheet over the screen: the tallest one that starts below the top. */
internal fun UiDevice.sheetScrollable(what: String): UiObject2 = poll(what) {
    findObjects(By.scrollable(true))
        .filter { it.visibleBounds.top > displayHeight / SHEET_TOP_SHARE }
        .maxByOrNull { it.visibleBounds.height() }
}

/** Flings the [list] down at most [times] times, then back up as far, stopping at either end. */
internal fun flingBoth(times: Int, list: () -> UiObject2) {
    listOf(Direction.DOWN, Direction.UP).forEach { direction -> fling(direction, times, list) }
}

/**
 * Flings the [list] of a sheet down only: the first fling may grow the sheet rather than scroll it, and a fling back
 * up at the top of its content would then close it.
 */
internal fun flingDown(times: Int, list: () -> UiObject2) = fling(Direction.DOWN, times, list)

/** The list is found again for each fling: a sheet that grows, or a list that reloads, replaces its node. */
private fun fling(direction: Direction, times: Int, list: () -> UiObject2) {
    var flings = 0

    while (flings < times && retrying("a fling") { list().fling(direction) }) flings++
}
