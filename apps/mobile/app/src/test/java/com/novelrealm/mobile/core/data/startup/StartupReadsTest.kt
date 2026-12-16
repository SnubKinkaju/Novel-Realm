package com.novelrealm.mobile.core.data.startup

import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartupReadsTest {

    @Test
    fun theReadsWaitForTheDispatcherOfTheDiskRunOnceAndTheStartWaitsForThem() = runTest {
        val io = StandardTestDispatcher(testScheduler, "io")
        var reads = 0
        val startup = StartupReads(backgroundScope, io, listOf({ reads++ }, { reads++ }))
        val beforeTheDisk = reads to startup.isDone

        startup.await()

        assertEquals(0 to false, beforeTheDisk)
        assertEquals(2, reads)
        assertTrue(startup.isDone)
    }

    @Test
    fun aReadThatFailsLeavesTheOthersAndTheStartGoesOn() = runTest {
        val io = StandardTestDispatcher(testScheduler, "io")
        val done = mutableListOf<String>()
        val startup = StartupReads(backgroundScope, io, listOf({ throw IOException("disk") }, { done += "banner" }))

        startup.await()

        assertEquals(listOf("banner"), done)
    }
}
