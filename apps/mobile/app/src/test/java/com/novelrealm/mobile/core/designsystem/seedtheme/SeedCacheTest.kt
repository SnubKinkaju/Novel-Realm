package com.novelrealm.mobile.core.designsystem.seedtheme

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeedCacheTest {
    @Test
    fun aPictureIsSampledOnceHoweverOftenItIsAskedFor() = runTest {
        val cache = SeedCache(capacity = 4)
        var samplings = 0

        repeat(3) { cache.get("banner") { samplings++; Result.success(RED) } }

        assertEquals(1, samplings)
        assertEquals(SampledSeed(RED), cache.peek("banner"))
    }

    @Test
    fun aGreyPictureIsKeptAndAFailureIsTriedAgain() = runTest {
        val cache = SeedCache(capacity = 4)
        var samplings = 0

        cache.get("grey") { samplings++; Result.success(null) }
        cache.get("grey") { samplings++; Result.success(null) }

        val failed = cache.get("offline") { Result.failure(IllegalStateException()) }

        assertEquals(1, samplings)
        assertEquals(SampledSeed(null), cache.peek("grey"))
        assertNull(failed)
        assertNull(cache.peek("offline"))
    }

    @Test
    fun theLeastRecentlyAskedPictureLeavesFirst() = runTest {
        val cache = SeedCache(capacity = 2)
        cache.get("first") { Result.success(RED) }
        cache.get("second") { Result.success(RED) }

        cache.peek("first")
        cache.get("third") { Result.success(RED) }

        assertEquals(SampledSeed(RED), cache.peek("first"))
        assertNull(cache.peek("second"))
    }

    private companion object {
        const val RED = 0xFFFF0000.toInt()
    }
}
