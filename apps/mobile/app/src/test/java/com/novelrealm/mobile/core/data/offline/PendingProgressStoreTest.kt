package com.novelrealm.mobile.core.data.offline

import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val READER = AccountKey("7")
private val OTHER = AccountKey("8")

class PendingProgressStoreTest {

    private val storage = InMemorySharedPreferences()

    private fun store(account: AccountKey? = READER) =
        PendingProgressStore(storage).apply { account?.let(::onSessionStarted) }

    @Test
    fun progressMadeOfflineOutlivesTheProcess() {
        store().apply {
            opened(5L)
            positioned(5L, 40)
        }

        val restarted = store()

        assertEquals(listOf(PendingProgress(5L, opened = true, percent = 40)), restarted.pending.value)
    }

    @Test
    fun aDeliveryKeepsWhatTheReaderAddedMeanwhile() {
        val store = store()
        store.opened(5L)

        val sent = store.pending.value.single()

        store.finished(5L)
        store.delivered(sent, READER)

        assertEquals(listOf(PendingProgress(5L, finished = true)), store.pending.value)
    }

    @Test
    fun theNextAccountNeverSeesTheProgressOfThePreviousWhichWaitsForItsReturn() {
        val store = store()
        store.finished(5L)

        store.onSessionEnded()
        store.onSessionStarted(OTHER)

        assertTrue(store.pending.value.isEmpty())

        store.onSessionEnded()
        store.onSessionStarted(READER)

        assertEquals(listOf(PendingProgress(5L, finished = true)), store.pending.value)
    }

    @Test
    fun aChangeNamingItsAccountLandsInItsListAfterTheSessionEnded() {
        val store = store()

        store.onSessionEnded()
        store.finished(5L, owner = READER)
        store.opened(6L)

        assertTrue(store.pending.value.isEmpty())
        assertEquals(listOf(PendingProgress(5L, finished = true)), store(READER).pending.value)
    }

    @Test
    fun theProgressKeptBeforeAccountsGoesToTheFirstAccountThatSignsIn() {
        storage.edit().putString("pending", """[{"chapterId":5,"finished":true}]""").apply()

        assertEquals(listOf(PendingProgress(5L, finished = true)), store(READER).pending.value)
        assertTrue(store(OTHER).pending.value.isEmpty())
    }

    @Test
    fun aDeletedAccountLosesItsList() {
        store().finished(5L)

        store(null).onAccountDeleted(READER)

        assertTrue(store(READER).pending.value.isEmpty())
    }
}
