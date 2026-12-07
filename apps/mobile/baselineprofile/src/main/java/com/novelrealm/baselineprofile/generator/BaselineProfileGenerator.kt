package com.novelrealm.baselineprofile.generator

import androidx.benchmark.macro.junit4.BaselineProfileRule
import com.novelrealm.baselineprofile.journey.TARGET_PACKAGE
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.signInOnce
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * The start of the app to its library in the baseline profile, and in the startup profile, which orders the dex files
 * for it. `./gradlew :app:generateBaselineProfile` runs it on an emulator of API 33 or later, with every journey of the
 * module: their JourneyRule then collects the code of each screen they visit, and the plugin merges it all.
 */
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun startup() = rule.collect(TARGET_PACKAGE, includeInStartupProfile = true) {
        startActivityAndWait()
        device.awaitLibrary()
    }
}
