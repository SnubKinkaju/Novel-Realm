package com.novelrealm.baselineprofile.startup

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import com.novelrealm.baselineprofile.journey.INSTALLED
import com.novelrealm.baselineprofile.journey.ITERATIONS
import com.novelrealm.baselineprofile.journey.TARGET_PACKAGE
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.signInOnce
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The start of the app to its library, cold, warm and hot, without any compiled code and with the baseline profile of
 * the APK. The time to full display is the library's: FirstDrawGate reports the app drawn once it shows its content.
 */
@RunWith(Parameterized::class)
class StartupBenchmark(private val compilation: CompilationMode) {

    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun startCold() = start(StartupMode.COLD)

    @Test
    fun startWarm() = start(StartupMode.WARM)

    @Test
    fun startHot() = start(StartupMode.HOT)

    private fun start(mode: StartupMode) = benchmark.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilation,
        startupMode = mode,
        iterations = ITERATIONS,
        // A warm or hot start needs the app in the background. A cold one kills it, and pressing Home first would only
        // add a task snapshot, which crashes the system of the VM's emulators.
        setupBlock = { if (mode != StartupMode.COLD) pressHome() },
    ) {
        startActivityAndWait()
        device.awaitLibrary()
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun compilations(): List<CompilationMode> = listOf(CompilationMode.None(), INSTALLED)
    }
}
