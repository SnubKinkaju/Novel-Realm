package com.novelrealm.baselineprofile.screen

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.Metric
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import com.novelrealm.baselineprofile.journey.ITERATIONS
import com.novelrealm.baselineprofile.journey.JourneyRule
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.frameMetric
import com.novelrealm.baselineprofile.journey.retrying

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

/** Flings the [list] down at most [times] times, then back up as far, stopping at either end. */
internal fun flingBoth(times: Int, list: () -> UiObject2) {
    listOf(Direction.DOWN, Direction.UP).forEach { direction -> fling(direction, times, list) }
}

/** The list is found again for each fling: a sheet that grows, or a list that reloads, replaces its node. */
private fun fling(direction: Direction, times: Int, list: () -> UiObject2) {
    var flings = 0

    while (flings < times && retrying("a fling") { list().fling(direction) }) flings++
}
