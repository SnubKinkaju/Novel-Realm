package com.novelrealm.baselineprofile.generator

import androidx.benchmark.macro.junit4.BaselineProfileRule
import com.novelrealm.baselineprofile.journey.TARGET_PACKAGE
import com.novelrealm.baselineprofile.journey.awaitLibrary
import com.novelrealm.baselineprofile.journey.signInOnce
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * The code of the deferred start, which the app runs once its first frame is drawn, on threads of its own: WorkManager,
 * the push and the downloads that it schedules, and the token of Firebase Cloud Messaging that the push asks for, where
 * FirebaseApp itself starts before the first frame. The journey to the library runs it too, but it belongs in the
 * baseline profile only, which the other journeys fill with it.
 */
private val DEFERRED_START = listOf(
    "Landroidx/work/",
    "Lcom/novelrealm/mobile/app/notify/",
    "Lcom/novelrealm/mobile/app/offline/",
    "Lcom/google/firebase/messaging/",
    "Lcom/google/firebase/installations/",
    "Lcom/google/android/gms/cloudmessaging/",
)

/**
 * The start of the app to its library in the baseline profile, and in the startup profile, which orders the dex files
 * for it: what the startup profile lists goes first into the primary dex, which it must fit. `./gradlew
 * :app:generateBaselineProfile` runs it on an emulator of API 33 or later, with every journey of the module: their
 * JourneyRule then collects the code of each screen they visit, and the plugin merges it all.
 */
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Before
    fun signIn() = signInOnce()

    @Test
    fun startup() =
        rule.collect(TARGET_PACKAGE, includeInStartupProfile = true, filterPredicate = ::beforeDeferredStart) {
            startActivityAndWait()
            device.awaitLibrary()
        }
}

private fun beforeDeferredStart(rule: String): Boolean {
    val type = rule.trimStart('H', 'S', 'P')

    return DEFERRED_START.none(type::startsWith)
}
