package com.novelrealm.mobile.core.ui.image

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConcurrentRequestsTest {
    @Test
    fun requestsForTheSameKeyWaitForTheFirstThenReadWhatItCached() = runTest {
        val requests = ConcurrentRequests<String>()
        val network = CompletableDeferred<String>()
        var fetches = 0
        var cached: String? = null

        val results = List(3) {
            async {
                requests.run("avatar") {
                    cached ?: network.await().also { fetches++; cached = it }
                }
            }
        }

        testScheduler.runCurrent()
        network.complete("picture")

        assertEquals(listOf("picture", "picture", "picture"), results.awaitAll())
        assertEquals(1, fetches)
    }

    @Test
    fun aFailedFirstRequestHandsOverToOneOfTheWaitingOnes() = runTest {
        val requests = ConcurrentRequests<String?> { it != null }
        val answers = ArrayDeque(listOf(null, "picture"))
        val gate = CompletableDeferred<Unit>()
        var attempts = 0

        val results = List(2) {
            async {
                requests.run("cover") {
                    gate.await()
                    attempts++
                    answers.removeFirstOrNull()
                }
            }
        }

        testScheduler.runCurrent()
        gate.complete(Unit)

        assertEquals(listOf(null, "picture"), results.awaitAll())
        assertEquals(2, attempts)
    }

    @Test
    fun differentKeysRunTogether() = runTest {
        val requests = ConcurrentRequests<Int>()
        var running = 0
        var most = 0
        val gate = CompletableDeferred<Unit>()

        val results = listOf("a", "b").map { key ->
            async {
                requests.run(key) {
                    running++
                    most = maxOf(most, running)
                    gate.await()
                    running--
                    key.length
                }
            }
        }

        testScheduler.runCurrent()
        gate.complete(Unit)

        assertEquals(listOf(1, 1), results.awaitAll())
        assertEquals(2, most)
    }

    @Test
    fun aCancelledFirstRequestHandsOverToAWaitingOne() = runTest {
        val requests = ConcurrentRequests<String>()
        val never = CompletableDeferred<String>()
        var attempts = 0

        val first = launch { requests.run("avatar") { attempts++; never.await() } }
        testScheduler.runCurrent()

        val second = async { requests.run("avatar") { attempts++; "picture" } }
        testScheduler.runCurrent()
        first.cancel()

        assertEquals("picture", second.await())
        assertEquals(2, attempts)
    }

    @Test
    fun aFirstRequestThatThrowsHandsOverAndKeepsItsException() = runTest {
        val requests = ConcurrentRequests<String>()
        val gate = CompletableDeferred<Unit>()

        val first = async { runCatching { requests.run("cover") { gate.await(); error("decoder") } } }
        testScheduler.runCurrent()

        val second = async { requests.run("cover") { "picture" } }
        testScheduler.runCurrent()
        gate.complete(Unit)

        assertTrue(first.await().exceptionOrNull() is IllegalStateException)
        assertEquals("picture", second.await())
    }

    @Test
    fun aCancelledWaiterLeavesTheFirstRequestAndFreesTheKey() = runTest {
        val requests = ConcurrentRequests<String>()
        val network = CompletableDeferred<String>()
        var fetches = 0

        val first = async { requests.run("banner") { fetches++; network.await() } }
        testScheduler.runCurrent()

        val waiter = launch { requests.run("banner") { fetches++; "waiter" } }
        testScheduler.runCurrent()
        waiter.cancel()
        network.complete("picture")

        assertEquals("picture", first.await())
        assertEquals("later", requests.run("banner") { "later" })
        assertEquals(1, fetches)
    }
}
