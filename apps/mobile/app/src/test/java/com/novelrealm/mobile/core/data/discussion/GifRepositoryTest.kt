package com.novelrealm.mobile.core.data.discussion

import com.novelrealm.client.model.GifAvailabilityResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class GifRepositoryTest {

    private var available = false
    private var failure: IOException? = null
    private var availabilityCalls = 0

    private val gifApi = FakeGifApi().apply {
        onAvailability = {
            availabilityCalls += 1
            failure?.let { throw it }
            GifAvailabilityResponse(available)
        }
    }

    private val repository = GifRepository(gifApi)

    @Test
    fun answerOfTheServerIsAskedOnce() = runTest {
        available = true

        assertTrue(repository.isAvailable())
        available = false
        assertTrue(repository.isAvailable())

        assertEquals(1, availabilityCalls)
    }

    @Test
    fun failedCallHidesTheFeatureUntilTheNextAsk() = runTest {
        failure = IOException("offline")
        assertFalse(repository.isAvailable())

        failure = null
        available = true
        assertTrue(repository.isAvailable())

        assertEquals(2, availabilityCalls)
    }
}
