package com.novelrealm.baselineprofile.journey

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingGfxInfoMetric
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.Metric
import androidx.test.platform.app.InstrumentationRegistry

private const val DEFAULT_ITERATIONS = 10

/**
 * Iterations of each measurement, whose reports give the median, minimum and maximum: the instrumentation argument
 * benchmarkIterations, else 10. The emulator runs 3, since its numbers only compare with each other.
 */
val ITERATIONS: Int = argument("benchmarkIterations")?.toIntOrNull() ?: DEFAULT_ITERATIONS

/**
 * The compiled state of an install from the release APK: ART compiles what the baseline profile of the APK lists, and
 * nothing else. The journeys measure the app as the owner's phone runs it after an install.
 */
val INSTALLED: CompilationMode = CompilationMode.Partial(BaselineProfileMode.Require)

/** The installed app the tests drive: the benchmarkRelease build of :app, com.novelrealm.mobile.benchmark. */
val TARGET_PACKAGE: String = argument("targetAppId")
    ?: error("targetAppId is missing: run the module through Gradle, or pass -e targetAppId to am instrument")

/** The title the reader journeys open, through the search of Explorer: one whose chapters are long enough to scroll. */
val READER_NOVEL: String = argument("benchmarkNovel") ?: "Shadow Slave"

/**
 * The frames of a journey. FrameTimingMetric reads them from the RenderThread of the app in the system trace, which the
 * owner's Xiaomi phone leaves unnamed in some iterations: the measurement then fails. There, benchmarkFrames=gfxinfo
 * reads them from dumpsys gfxinfo instead, with the percentiles and the janky frames that HWUI counts.
 */
@OptIn(ExperimentalMetricApi::class)
fun frameMetric(): Metric =
    if (argument("benchmarkFrames") == "gfxinfo") FrameTimingGfxInfoMetric() else FrameTimingMetric()

/**
 * The account the tests sign in with when the app has no session, from the instrumentation arguments
 * benchmarkEmail and benchmarkPassword, so that no password is written in the sources. Gradle passes them with
 * -Pandroid.testInstrumentationRunnerArguments.benchmarkEmail=..., am instrument with -e benchmarkEmail ....
 */
internal fun credentials(): Pair<String, String> {
    val email = argument("benchmarkEmail")
    val password = argument("benchmarkPassword")

    check(email != null && password != null) {
        "The app asks to sign in: pass benchmarkEmail and benchmarkPassword as instrumentation arguments"
    }

    return email to password
}

private fun argument(name: String): String? =
    InstrumentationRegistry.getArguments().getString(name)?.takeIf { it.isNotBlank() }
