package com.novelrealm.mobile.core.data.offline

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class PendingProgressStoreTest {

    private val storage = InMemorySharedPreferences()

    @Test
    fun progressMadeOfflineOutlivesTheProcess() {
        PendingProgressStore(storage).apply {
            opened(5L)
            positioned(5L, 40)
        }

        val restarted = PendingProgressStore(storage)

        assertEquals(listOf(PendingProgress(5L, opened = true, percent = 40)), restarted.pending.value)
    }

    @Test
    fun aDeliveryKeepsWhatTheReaderAddedMeanwhile() {
        val store = PendingProgressStore(storage)
        store.opened(5L)

        val sent = store.pending.value.single()

        store.finished(5L)
        store.delivered(sent)

        assertEquals(listOf(PendingProgress(5L, finished = true)), store.pending.value)
    }
}
