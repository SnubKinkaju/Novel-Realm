package com.novelrealm.mobile.core.data.live

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class ReconnectionPolicyTest {

    @Test
    fun eachFailureDoublesTheWaitUpToItsMaximum() {
        val policy = ReconnectionPolicy()

        val delays = List(7) { policy.nextDelay() }

        assertEquals(listOf(1, 2, 4, 8, 16, 30, 30).map { it.seconds }, delays)
    }

    @Test
    fun aConnectionThatHeldBringsTheWaitBackToItsStart() {
        val clock = TestTimeSource()
        val policy = ReconnectionPolicy(timeSource = clock)
        repeat(4) { policy.nextDelay() }

        policy.opened()
        clock += 10.seconds

        assertEquals(1.seconds, policy.nextDelay())
        assertEquals(2.seconds, policy.nextDelay())
    }

    @Test
    fun aConnectionThatEndedSoonAfterOpeningCountsAsAFailure() {
        val clock = TestTimeSource()
        val policy = ReconnectionPolicy(timeSource = clock)

        val delays = List(6) {
            policy.opened()
            clock += 3.seconds
            policy.nextDelay()
        }

        assertEquals(listOf(1, 2, 4, 8, 16, 30).map { it.seconds }, delays)
    }

    @Test
    fun onlyTheLastConnectionDecidesWhetherTheWaitStartsAgain() {
        val clock = TestTimeSource()
        val policy = ReconnectionPolicy(timeSource = clock)
        policy.opened()
        clock += 1.minutes
        policy.nextDelay()

        policy.nextDelay()

        assertEquals(4.seconds, policy.nextDelay())
    }

    @Test
    fun onlyAConnectionAfterTheFirstMayHaveMissedChanges() {
        val policy = ReconnectionPolicy()

        assertEquals(listOf(false, true, true), List(3) { policy.opened() })
    }
}
