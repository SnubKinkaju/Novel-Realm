package com.novelrealm.baselineprofile.scroll

import com.novelrealm.baselineprofile.journey.ITERATIONS
import com.novelrealm.baselineprofile.journey.JourneyRule
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.openChapter
import com.novelrealm.baselineprofile.journey.openReaderNovel
import com.novelrealm.baselineprofile.journey.scrollChapter
import com.novelrealm.baselineprofile.journey.scrollLibrary
import com.novelrealm.baselineprofile.journey.signInOnce
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The frames of the two lists the owner scrolls most: the tabs of the library and the text of a chapter. */
class ScrollBenchmark {

    @get:Rule
    val benchmark = JourneyRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun scrollLibrary() = benchmark.measureRepeated(
        iterations = ITERATIONS,
        setupBlock = {
            startActivityAndWait()
            device.awaitLibrary()
        },
    ) {
        device.scrollLibrary()
    }

    @Test
    fun scrollChapter() = benchmark.measureRepeated(
        iterations = ITERATIONS,
        // A new process each time: the app left on a chapter would open on it again, not on the library.
        setupBlock = {
            killProcess()
            startActivityAndWait()
            device.awaitLibrary()
            device.openReaderNovel()
            device.openChapter()
        },
    ) {
        device.scrollChapter()
    }
}
