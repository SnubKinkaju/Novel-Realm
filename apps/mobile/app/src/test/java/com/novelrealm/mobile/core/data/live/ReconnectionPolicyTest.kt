package com.novelrealm.mobile.core.data.live

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class ReconnectionPolicyTest {

    @Test
    fun eachFailureDoublesTheWaitUpToItsMaximum() {
        val policy = ReconnectionPolicy()

        val delays = List(7) { policy.nextDelay() }

        assertEquals(listOf(1, 2, 4, 8, 16, 30, 30).map { it.seconds }, delays)
    }

    @Test
    fun anOpenConnectionBringsTheWaitBackToItsStart() {
        val policy = ReconnectionPolicy()
        repeat(4) { policy.nextDelay() }

        policy.opened()

        assertEquals(1.seconds, policy.nextDelay())
        assertEquals(2.seconds, policy.nextDelay())
    }

    @Test
    fun onlyAConnectionAfterTheFirstMayHaveMissedChanges() {
        val policy = ReconnectionPolicy()

        assertEquals(listOf(false, true, true), List(3) { policy.opened() })
    }
}
