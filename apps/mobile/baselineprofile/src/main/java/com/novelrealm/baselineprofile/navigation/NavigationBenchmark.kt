package com.novelrealm.baselineprofile.navigation

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.Metric
import com.novelrealm.baselineprofile.journey.ITERATIONS
import com.novelrealm.baselineprofile.journey.JourneyRule
import com.novelrealm.baselineprofile.journey.OpeningSection
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.awaitNovelPage
import com.novelrealm.baselineprofile.journey.backToLibrary
import com.novelrealm.baselineprofile.journey.frameMetric
import com.novelrealm.baselineprofile.journey.openChapter
import com.novelrealm.baselineprofile.journey.openFirstNovel
import com.novelrealm.baselineprofile.journey.openingMetrics
import com.novelrealm.baselineprofile.journey.openProfile
import com.novelrealm.baselineprofile.journey.openReaderNovel
import com.novelrealm.baselineprofile.journey.signInOnce
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * The frames of the transitions the owner finds slow, each the first of its kind in a new process, as after a start
 * of the app: the code and the shaders of the screen are then the coldest.
 */
class NavigationBenchmark {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun openNovelFromLibrary() = transition(setup = {}, openingMetrics(OpeningSection.Novel)) {
        device.openFirstNovel()
    }

    @Test
    fun backFromNovel() = transition(setup = { device.openFirstNovel() }) { device.backToLibrary() }

    @Test
    fun openProfile() = transition(setup = {}, openingMetrics(OpeningSection.Profile)) { device.openProfile() }

    @Test
    fun backFromReader() = transition(setup = {
        device.openReaderNovel()
        device.openChapter()
    }) {
        device.pressBack()
        device.awaitNovelPage()
    }

    private fun transition(
        setup: MacrobenchmarkScope.() -> Unit,
        metrics: List<Metric> = listOf(frameMetric()),
        measure: MacrobenchmarkScope.() -> Unit,
    ) = benchmark.measureRepeated(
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
}
