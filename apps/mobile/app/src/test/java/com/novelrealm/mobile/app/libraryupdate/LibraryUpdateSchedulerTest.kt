package com.novelrealm.mobile.app.libraryupdate

import android.net.NetworkCapabilities
import androidx.work.WorkInfo
import com.novelrealm.mobile.core.data.library.refresh.DeviceRestriction
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateScope
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettings
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class LibraryUpdateSchedulerTest {

    @Test
    fun anUpdateTurnedOffIsNotScheduled() {
        assertNull(periodicRequestOf(LibraryUpdateSettings()))
    }

    @Test
    fun theScheduledUpdateRunsEveryIntervalWithMihonsFlexAndBackOff() {
        val request = periodicRequestOf(LibraryUpdateSettings(intervalHours = 12)).let(::requireNotNull)
        val spec = request.workSpec

        assertEquals(listOf(TimeUnit.HOURS.toMillis(12), TimeUnit.MINUTES.toMillis(10), TimeUnit.MINUTES.toMillis(10)),
            listOf(spec.intervalDuration, spec.flexDuration, spec.backoffDelayDuration))
        assertEquals(setOf(TAG, WORK_NAME_AUTO, "$WORK_NAME_AUTO:12h:wifi"),
            request.tags - LibraryUpdateWorker::class.java.name)
    }

    @Test
    fun aLaunchLeavesAloneTheUpdateWorkManagerHoldsAsAsked() {
        val daily = LibraryUpdateSettings(intervalHours = LibraryUpdateSettings.DAILY)
        val held = scheduled(WorkInfo.State.ENQUEUED, daily)

        val asked = listOf(
            isScheduledAsAsked(daily, listOf(held)),
            isScheduledAsAsked(daily, listOf(scheduled(WorkInfo.State.ENQUEUED, daily.copy(intervalHours = 12)))),
            isScheduledAsAsked(daily, listOf(scheduled(WorkInfo.State.CANCELLED, daily))),
            isScheduledAsAsked(daily, emptyList()),
            isScheduledAsAsked(LibraryUpdateSettings(), emptyList()),
            isScheduledAsAsked(LibraryUpdateSettings(), listOf(held)),
        )

        assertEquals(listOf(true, false, false, false, true, false), asked)
    }

    @Test
    fun theDeviceRestrictionsBecomeTheConstraintsOfTheWork() {
        val wifi = constraintsOf(setOf(DeviceRestriction.ONLY_ON_WIFI))
        val strict = constraintsOf(DeviceRestriction.entries.toSet())

        val wifiNetwork = wifi.requiredNetworkRequest.let(::requireNotNull)
        val strictNetwork = strict.requiredNetworkRequest.let(::requireNotNull)

        assertEquals(listOf(false, true), listOf(wifi.requiresCharging(), wifi.requiresBatteryNotLow()))
        assertEquals(listOf(true, false, false), listOf(wifiNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
            wifiNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
            wifiNetwork.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)))
        assertEquals(listOf(true, true), listOf(strict.requiresCharging(),
            strictNetwork.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)))
    }

    @Test
    fun anAskedUpdateCarriesItsShelf() {
        val request = manualRequestOf(LibraryUpdateScope.Shelf(4))

        assertEquals(4L, request.workSpec.input.getLong(KEY_SCOPE, -1))
        assertEquals(setOf(TAG, WORK_NAME_MANUAL), request.tags - LibraryUpdateWorker::class.java.name)
    }

    private fun scheduled(state: WorkInfo.State, settings: LibraryUpdateSettings) =
        WorkInfo(UUID.randomUUID(), state, setOf(TAG, WORK_NAME_AUTO, scheduleTagOf(settings)))
}
