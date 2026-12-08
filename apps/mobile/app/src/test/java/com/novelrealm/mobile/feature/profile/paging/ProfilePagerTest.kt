package com.novelrealm.mobile.feature.profile.paging

import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection.HTTP_FORBIDDEN

class ProfilePagerTest {
    private data class Entry(val id: Long, val body: String? = null)

    @Test
    fun retryRevealsOnlyTheRequestedPostAndRetainsTheNextPage() = runTest {
        val first = Entry(1)
        val second = Entry(2)
        val pager = ProfilePager(this, Entry::id) { cursor ->
            val slice = if (cursor == null) ProfileSlice(listOf(first, second), "next")
                else ProfileSlice(listOf(second, Entry(3)), null)
            ApiResult.Success(slice)
        }

        pager.load(first = true)
        testScheduler.runCurrent()

        val networkError = ApiResult.Error(null, "offline")
        pager.reveal(first.id) { networkError }
        testScheduler.runCurrent()
        assertEquals(networkError, pager.page.value.revealErrors[first.id])
        assertNull(pager.page.value.error)

        val revealed = first.copy(body = "First ending")
        pager.reveal(first.id) { ApiResult.Success(revealed) }
        testScheduler.runCurrent()
        pager.load(first = false)
        testScheduler.runCurrent()
        assertEquals(listOf(revealed, second, Entry(3)), pager.page.value.items)
        assertTrue(pager.page.value.revealErrors.isEmpty())
    }

    @Test
    fun anEarlierRevealCannotRestoreContentAfterAccessIsLost() = runTest {
        val first = Entry(1)
        var allowed = true
        val denied = ApiResult.Error(HTTP_FORBIDDEN, "Private profile")
        val pager = ProfilePager(this, Entry::id) {
            if (allowed) ApiResult.Success(ProfileSlice(listOf(first), null)) else denied
        }

        pager.load(first = true)
        testScheduler.runCurrent()

        val reply = CompletableDeferred<ApiResult<Entry>>()
        pager.reveal(first.id) { reply.await() }
        testScheduler.runCurrent()
        assertEquals(setOf(first.id), pager.page.value.revealing)

        allowed = false
        pager.load(first = true)
        testScheduler.runCurrent()
        reply.complete(ApiResult.Success(first.copy(body = "Hidden ending")))
        testScheduler.runCurrent()
        assertTrue(pager.page.value.items.isEmpty())
        assertEquals(denied, pager.page.value.error)
    }

    @Test
    fun aRefreshKeepsTheRowsUntilTheFirstPageReplacesThem() = runTest {
        val reply = CompletableDeferred<ApiResult<ProfileSlice<Entry>>>()
        var refreshed = false
        val pager = ProfilePager(this, Entry::id) { cursor ->
            when {
                refreshed -> reply.await()
                cursor == null -> ApiResult.Success(ProfileSlice(listOf(Entry(1), Entry(2)), "next"))
                else -> ApiResult.Success(ProfileSlice(listOf(Entry(3)), "last"))
            }
        }

        pager.load(first = true)
        testScheduler.runCurrent()
        pager.load(first = false)
        testScheduler.runCurrent()

        refreshed = true
        pager.load(first = true)
        pager.load(first = false)
        testScheduler.runCurrent()
        assertEquals(listOf(Entry(1), Entry(2), Entry(3)), pager.page.value.items)
        assertTrue(pager.page.value.refreshing)

        reply.complete(ApiResult.Success(ProfileSlice(listOf(Entry(4), Entry(1)), "next")))
        testScheduler.runCurrent()
        assertEquals(listOf(Entry(4), Entry(1)), pager.page.value.items)
        assertFalse(pager.page.value.refreshing)
        assertFalse(pager.page.value.loading)
    }

    @Test
    fun aFailedRefreshKeepsTheRowsWithoutAnError() = runTest {
        var offline = false
        val pager = ProfilePager(this, Entry::id) {
            if (offline) ApiResult.Error(null, "offline") else ApiResult.Success(ProfileSlice(listOf(Entry(1)), null))
        }

        pager.load(first = true)
        testScheduler.runCurrent()

        offline = true
        pager.load(first = true)
        testScheduler.runCurrent()
        assertEquals(listOf(Entry(1)), pager.page.value.items)
        assertNull(pager.page.value.error)
        assertFalse(pager.page.value.refreshing)
    }

    @Test
    fun onlyAListAlreadyShownRefreshesInPlace() = runTest {
        val reply = CompletableDeferred<ApiResult<ProfileSlice<Entry>>>()
        var calls = 0
        val pager = ProfilePager(this, Entry::id) {
            calls++

            when (calls) {
                1 -> ApiResult.Error(null, "offline")
                2 -> ApiResult.Success(ProfileSlice(emptyList(), null))
                else -> reply.await()
            }
        }

        pager.load(first = true)
        testScheduler.runCurrent()
        pager.load(first = true)
        assertFalse(pager.page.value.refreshing)
        assertFalse(pager.page.value.empty)

        testScheduler.runCurrent()
        pager.load(first = true)
        testScheduler.runCurrent()
        assertTrue(pager.page.value.refreshing)
        assertTrue(pager.page.value.empty)

        reply.complete(ApiResult.Success(ProfileSlice(emptyList(), null)))
        testScheduler.runCurrent()
    }

    @Test
    fun aReturnReadsAgainThePagesShownAndKeepsThem() = runTest {
        val cursors = mutableListOf<String?>()
        val pager = ProfilePager(this, Entry::id) { cursor ->
            cursors += cursor

            val page = cursor?.toLong() ?: 0L
            ApiResult.Success(ProfileSlice((1L..20L).map { Entry(page * 100 + it) }, "${page + 1}".takeIf { page < 2 }))
        }

        pager.load(first = true)
        testScheduler.runCurrent()
        pager.load(first = false)
        testScheduler.runCurrent()
        pager.load(first = false)
        testScheduler.runCurrent()
        cursors.clear()
        pager.refresh()
        testScheduler.runCurrent()

        assertEquals(60, pager.page.value.items.size)
        assertEquals(listOf(null, "1", "2"), cursors)
        assertNull(pager.page.value.cursor)
        assertFalse(pager.page.value.refreshing)
    }
}
