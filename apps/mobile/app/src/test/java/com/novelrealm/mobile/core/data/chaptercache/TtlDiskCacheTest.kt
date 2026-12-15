// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, core/common/src/test/kotlin/mihon/core/common/cache/TtlDiskCacheTest.kt.
// Modified for Novel Realm: JUnit 4, and without the cases of the sizes, open, contains, clear and warmUp.
package com.novelrealm.mobile.core.data.chaptercache

import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val THREADS = 8
private const val WRITES_PER_THREAD = 50

class TtlDiskCacheTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val directory get() = File(folder.root, "cache")

    private val index get() = File(folder.root, "index/cache.index")

    private var time = 1_000_000_000L

    private fun TestScope.cache(
        ttl: Duration = 1.hours,
        saveDelay: Duration = Duration.ZERO,
        dispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
    ) = TtlDiskCache(directory, index, ttl, backgroundScope, dispatcher, CacheClock({ time }, saveDelay))

    private suspend fun TtlDiskCache.put(key: String, value: String) = put(key) { it.write(value.toByteArray()) }

    private suspend fun TtlDiskCache.read(key: String) = get(key)?.readText()

    private fun entryFiles() = directory.listFiles().orEmpty().toList()

    @Test
    fun aValueReadsAsItWasPut() = runTest {
        val cache = cache()

        cache.put("a", "one")

        assertEquals("one", cache.read("a"))
        assertNull(cache.read("b"))
    }

    @Test
    fun aKeyPutAgainHoldsItsNewValue() = runTest {
        val cache = cache()

        cache.put("a", "one")
        cache.put("a", "two!")

        assertEquals("two!", cache.read("a"))
        assertEquals(1, entryFiles().size)
    }

    @Test
    fun anEntryExpiresItsTtlAfterItWasWritten() = runTest {
        val cache = cache(ttl = 10.seconds)

        cache.put("a", "one")
        time += 9_000

        assertEquals("one", cache.read("a"))

        time += 1_000

        assertNull(cache.read("a"))
        assertEquals(0, entryFiles().size)
    }

    @Test
    fun theExpiredEntriesGoAsOthersAreWritten() = runTest {
        val cache = cache(ttl = 10.seconds)

        cache.put("a", "aaaa")
        time += 5_000
        cache.put("b", "bbbb")
        time += 5_000
        cache.put("c", "cccc")

        assertEquals(2, entryFiles().size)
        assertEquals("bbbb", cache.read("b"))
    }

    @Test
    fun anEntryAndItsAgeOutliveTheCache() = runTest {
        cache(ttl = 10.seconds).put("a", "one")
        time += 5_000

        val reopened = cache(ttl = 10.seconds)

        assertEquals("one", reopened.read("a"))

        time += 5_000

        assertNull(reopened.read("a"))
    }

    @Test
    fun theTimesOfTheWritesComeFromTheIndexRatherThanFromTheFiles() = runTest {
        val file = cache(ttl = 10.seconds).put("a", "one")

        // As a backup restored, or a file system that keeps no times, might leave it.
        file.setLastModified(0)

        assertEquals("one", cache(ttl = 10.seconds).read("a"))
    }

    @Test
    fun withoutAnIndexTheTimesOfTheFilesStandIn() = runTest {
        val file = cache(ttl = 10.seconds).put("a", "one")

        index.delete()
        file.setLastModified(time)

        assertEquals("one", cache(ttl = 10.seconds).read("a"))

        index.delete()
        file.setLastModified(time - 10_000)

        assertNull(cache(ttl = 10.seconds).read("a"))
    }

    @Test
    fun theLinesOfTheIndexItCannotReadAreSkipped() = runTest {
        val cache = cache()

        cache.put("a", "one")
        cache.put("b", "two")
        index.appendText("cut-sho")

        val reopened = cache()

        assertEquals("one", reopened.read("a"))
        assertEquals("two", reopened.read("b"))
    }

    @Test
    fun aRemovedEntryStaysRemoved() = runTest {
        val cache = cache()

        cache.put("a", "one")
        cache.put("b", "two")

        assertTrue(cache.remove("a"))
        assertFalse(cache.remove("a"))

        val reopened = cache()

        assertNull(reopened.read("a"))
        assertEquals("two", reopened.read("b"))
    }

    @Test
    fun aBurstOfChangesSavesTheIndexOnceAfterTheDelay() = runTest {
        val cache = cache(saveDelay = 200.milliseconds)

        cache.put("a", "one")
        cache.put("b", "two")
        cache.put("c", "three")

        assertFalse(index.exists())

        advanceTimeBy(199.milliseconds)

        assertFalse(index.exists())

        advanceTimeBy(1.milliseconds)
        runCurrent()

        assertEquals(4, index.readLines().size)
    }

    @Test
    fun filesDeletedBehindItsBackReadAsAbsent() = runTest {
        val cache = cache()
        val a = cache.put("a", "one")

        cache.put("b", "two")
        a.delete()

        assertNull(cache.get("a"))

        directory.deleteRecursively()

        assertNull(cache.get("b"))

        cache.put("c", "three")

        assertEquals("three", cache.read("c"))
        assertEquals("three", cache().read("c"))
    }

    @Test
    fun aWriteThatFailsStoresNothing() = runTest {
        val cache = cache()

        cache.put("a", "one")

        val failure = runCatching {
            cache.put("a") {
                it.write("partial".toByteArray())

                throw IOException("disk full")
            }
        }

        assertTrue(failure.exceptionOrNull() is IOException)
        assertEquals("one", cache.read("a"))
        assertEquals(1, entryFiles().size)
    }

    @Test
    fun theWritesLeftUnfinishedAreDeleted() = runTest {
        directory.mkdirs()
        File(directory, "abc.tmp-1").writeText("partial")
        index.parentFile?.mkdirs()

        val unfinished = File(index.parentFile, "cache.index.tmp-1").apply { writeText("partial") }

        assertNull(cache().get("abc"))
        assertEquals(0, entryFiles().size)
        assertFalse(unfinished.exists())
    }

    @Test
    fun theIndexStaysWhenTheEntriesAreClearedFromOutside() = runTest {
        val cache = cache(ttl = 10.seconds)

        cache.put("a", "one")
        time += 5_000
        cache.put("b", "two")
        directory.deleteRecursively()

        val reopened = cache(ttl = 10.seconds)

        assertNull(reopened.get("a"))
        assertTrue(index.exists())

        reopened.put("c", "three")
        time += 5_000

        assertEquals("three", cache(ttl = 10.seconds).read("c"))
        // The header and c: a and b dropped, as their files were gone.
        assertEquals(2, index.readLines().size)
    }

    @Test
    fun everyEntryWrittenFromSeveralThreadsIsKept() = runTest {
        Executors.newFixedThreadPool(THREADS).asCoroutineDispatcher().use { threads ->
            val cache = cache(dispatcher = threads)

            (0 until THREADS).map { thread ->
                launch(threads) { repeat(WRITES_PER_THREAD) { cache.put("$thread-$it", "$thread-$it") } }
            }.joinAll()

            (0 until THREADS).forEach { thread ->
                repeat(WRITES_PER_THREAD) { assertEquals("$thread-$it", cache.read("$thread-$it")) }
            }
        }

        assertEquals(THREADS * WRITES_PER_THREAD, entryFiles().size)
    }

    @Test
    fun aFileIsNamedAfterAHashOfItsKey() = runTest {
        val cache = cache()
        val file = cache.put("https://example.org/a/b", "x")

        assertEquals(64, file.name.length)
        assertEquals(directory, file.parentFile)
        assertNotNull(cache.get("https://example.org/a/b"))
    }

    @Test
    fun theEntriesWrittenBeforeTheClockWentBackExpireTheirTtlAfterItDid() = runTest {
        val cache = cache(ttl = 10.seconds)

        cache.put("a", "aaaa")
        time -= 5_000
        cache.put("b", "bbbb")
        time += 9_000

        assertEquals("aaaa", cache.read("a"))

        time += 1_000
        cache.put("c", "cccc")

        assertNull(cache.read("a"))
        assertNull(cache.read("b"))
        assertEquals(1, entryFiles().size)
    }

    @Test
    fun anIndexThatMissesFilesIsWrittenAgain() = runTest {
        cache().put("a", "one")
        File(directory, "abc").writeText("two")
        index.setLastModified(1_000)

        val reopened = cache()

        assertNull(reopened.get("b"))
        assertTrue(index.lastModified() != 1_000L)
        assertEquals(3, index.readLines().size)
    }
}
