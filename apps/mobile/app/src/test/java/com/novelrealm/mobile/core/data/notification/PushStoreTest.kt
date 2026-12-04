package com.novelrealm.mobile.core.data.notification

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PushStoreTest {

    private val storage = InMemorySharedPreferences()
    private val store = PushStore(storage)

    @Test
    fun theSeqOnlyRisesWhatEverOrderThePushesArriveIn() {
        store.recordSeq(12)
        store.recordSeq(7)

        assertEquals(12L, store.highestSeq.value)
        assertEquals(12L, PushStore(storage).highestSeq.value)
    }

    @Test
    fun aRegistrationIsTheSameOnlyForTheSameTokenAndChannels() {
        store.saveRegistration("token-1", ALL_CHANNELS_ON)

        assertTrue(store.isRegistered("token-1", ALL_CHANNELS_ON))
        assertFalse(store.isRegistered("token-1", ALL_CHANNELS_ON.copy(reactions = false)))
        assertFalse(store.isRegistered("token-2", ALL_CHANNELS_ON))
    }

    @Test
    fun clearingForgetsEverythingTheSessionKept() {
        store.recordSeq(3)
        store.saveRegistration("token-1", ALL_CHANNELS_ON)
        store.markPermissionAsked()

        store.clear()

        assertNull(store.highestSeq.value)
        assertNull(store.registeredToken())
        assertFalse(store.permissionAsked.value)
        assertFalse(PushStore(storage).permissionAsked.value)
    }
}
