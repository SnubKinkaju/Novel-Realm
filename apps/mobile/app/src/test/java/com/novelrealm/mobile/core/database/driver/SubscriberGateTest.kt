package com.novelrealm.mobile.core.database.driver

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SubscriberGateTest {

    @Test
    fun aHiddenScreenRunsNothingAndOnlyTheLatestChangeOnceShownAgain() = runTest {
        val gate = SubscriberGate()
        val changes = MutableSharedFlow<Int>(extraBufferCapacity = 64)
        val runs = mutableListOf<Int>()
        val kept = changes.pausedWhileUnsubscribed().onEach { runs += it }
            .stateIn(backgroundScope + gate, SharingStarted.Eagerly, 0)
        val screen = kept.map { it }.stateIn(backgroundScope + gate, gate.whileSubscribed(5.seconds), 0)
        val shown = backgroundScope.launch { screen.collect {} }

        runCurrent()
        changes.emit(1)
        runCurrent()
        shown.cancel()
        advanceTimeBy(6_000)
        runCurrent()
        (2..60).forEach { changes.emit(it) }
        runCurrent()

        assertEquals(listOf(1), runs)

        backgroundScope.launch { screen.collect {} }
        runCurrent()

        assertEquals(listOf(1, 60), runs)
        assertEquals(60, screen.value)
    }

    @Test
    fun aCardIsKeptWhileItsScreenIsHiddenAndStoppedOnceScrolledAway() = runTest {
        val gate = SubscriberGate()
        var starts = 0
        val card = flow<Int> {
            starts++
            awaitCancellation()
        }.stateIn(backgroundScope + gate, gate.whileShown(5.seconds), 0)

        val screen = MutableStateFlow(0).stateIn(backgroundScope + gate, gate.whileSubscribed(5.seconds), 0)
        val hidden = listOf(backgroundScope.launch { screen.collect {} }, backgroundScope.launch { card.collect {} })

        runCurrent()
        hidden.forEach { it.cancel() }
        advanceTimeBy(60_000)
        backgroundScope.launch { screen.collect {} }

        val scrolledAway = backgroundScope.launch { card.collect {} }

        runCurrent()

        val startsOnReturn = starts

        scrolledAway.cancel()
        advanceTimeBy(6_000)
        backgroundScope.launch { card.collect {} }
        runCurrent()

        assertEquals(1 to 2, startsOnReturn to starts)
    }

    @Test
    fun aFlowWithoutAGatePassesEveryValue() = runTest {
        val changes = MutableSharedFlow<Int>(extraBufferCapacity = 8)
        val runs = mutableListOf<Int>()
        val collected = backgroundScope.launch { changes.pausedWhileUnsubscribed().collect { runs += it } }

        runCurrent()
        (1..3).forEach { changes.emit(it) }
        runCurrent()
        collected.cancel()

        assertEquals(listOf(1, 2, 3), runs)
    }
}
