package com.novelrealm.mobile.core.database.write

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class NovelWriteLocksTest {

    private val locks = NovelWriteLocks()

    @Test
    fun twoWritersOfOneNovelNeverInterleaveTheirPages() = runTest {
        val log = mutableListOf<String>()
        val writers = listOf("a", "b").map { writer ->
            async {
                locks.withLock(1) {
                    repeat(3) { page ->
                        log += "$writer$page"
                        yield()
                    }
                }
            }
        }

        writers.awaitAll()

        assertEquals(listOf("a0", "a1", "a2", "b0", "b1", "b2"), log)
    }

    @Test
    fun writersOfTwoNovelsRunSideBySide() = runTest {
        val second = CompletableDeferred<Unit>()
        val first = launch { locks.withLock(1) { second.await() } }

        locks.withLock(2) { second.complete(Unit) }
        first.join()

        assertEquals(0, locks.lockedCount())
    }

    @Test
    fun aLockIsForgottenOnceNoWriterHoldsIt() = runTest {
        locks.withLock(1) { assertEquals(1, locks.lockedCount()) }

        assertEquals(0, locks.lockedCount())
    }
}
