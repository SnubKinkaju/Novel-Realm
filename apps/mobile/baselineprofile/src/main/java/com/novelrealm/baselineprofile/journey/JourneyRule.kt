package com.novelrealm.baselineprofile.journey

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.Metric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** The instrumentation argument through which the baselineprofile plugin enables one kind of rule only. */
private const val ENABLED_RULES = "androidx.benchmark.enabledRules"

/**
 * Runs of each journey when it collects the profile: the code a journey runs shows from its first run, and the
 * module holds about seventy journeys, each a new process per run.
 */
private const val PROFILE_RUNS = 3
private const val STABLE_PROFILE_RUNS = 2

/**
 * The rule of the journeys, which measures them or collects the baseline profile from them. `./gradlew
 * :app:generateBaselineProfile` enables only the baseline profile rules: each journey then records the code it runs,
 * so that the profile of the app covers every screen a journey visits, each journey written once. Any other run, a
 * benchmark run or a plain `am instrument`, measures the frames of the journey.
 */
class JourneyRule : TestRule {

    private val measurement = MacrobenchmarkRule()
    private val profile = BaselineProfileRule()

    private val collecting: Boolean = InstrumentationRegistry.getArguments().getString(ENABLED_RULES)
        ?.lowercase()
        ?.split(',')
        ?.map(String::trim)
        ?.let { rules -> "baselineprofile" in rules && "macrobenchmark" !in rules }
        ?: false

    override fun apply(base: Statement, description: Description): Statement =
        if (collecting) profile.apply(base, description) else measurement.apply(base, description)

    /**
     * Measures [metrics], the frames by default, of [measureBlock] in the installed state of the app, each of the
     * [iterations] prepared by [setupBlock]; or, when the run generates the profile, collects the code that
     * [setupBlock] then [measureBlock] run.
     */
    fun measureRepeated(
        iterations: Int,
        setupBlock: MacrobenchmarkScope.() -> Unit,
        metrics: List<Metric> = listOf(frameMetric()),
        measureBlock: MacrobenchmarkScope.() -> Unit,
    ) {
        if (collecting) {
            profile.collect(TARGET_PACKAGE, maxIterations = PROFILE_RUNS, stableIterations = STABLE_PROFILE_RUNS) {
                setupBlock()
                measureBlock()
            }
        } else {
            measurement.measureRepeated(
                packageName = TARGET_PACKAGE,
                metrics = metrics,
                compilationMode = INSTALLED,
                iterations = iterations,
                setupBlock = setupBlock,
                measureBlock = measureBlock,
            )
        }
    }
}
