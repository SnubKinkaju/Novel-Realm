package com.novelrealm.mobile.core.data.library.entry

import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.core.network.dataOrNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val READER = 1L
private const val DUNE = 5L
private const val HYPERION = 6L

class LibraryMembershipTest {
    private var now = 0L
    private var account: Long? = READER
    private var downloads = 0
    private val api = FakeLibraryEntryApi().apply {
        onList = {
            downloads++
            listOf(libraryEntry(followedNovel(DUNE)))
        }

        onAdd = { libraryEntry(followedNovel(it.novelId)) }
    }

    private val membership = LibraryMembership({ account }, { now })
    private val repository = LibraryRepository(api, membership)

    @Test
    fun theLibraryIsDownloadedOnceWhileItsNovelsAreFresh() = runTest {
        repository.memberIds()
        now += MEMBERSHIP_FRESH_MILLIS - 1

        assertEquals(setOf(DUNE), repository.memberIds().dataOrNull())
        assertEquals(1, downloads)

        now += 1
        repository.memberIds()
        assertEquals(2, downloads)
    }

    @Test
    fun anAdditionOrARemovalChangesTheNovelsWithoutADownload() = runTest {
        repository.memberIds()

        repository.add(HYPERION)
        repository.remove(DUNE)

        assertEquals(setOf(HYPERION), repository.memberIds().dataOrNull())
        assertEquals(1, downloads)
    }

    @Test
    fun anotherAccountFindsNothing() = runTest {
        repository.memberIds()

        account = READER + 1

        assertNull(membership.fresh())
    }

    @Test
    fun aDownloadThatAWriteOvertookKeepsNothing() = runTest(UnconfinedTestDispatcher()) {
        val answer = CompletableDeferred<Unit>()
        api.onList = {
            answer.await()
            listOf(libraryEntry(followedNovel(DUNE)))
        }

        val download = async { repository.getLibrary() }
        repository.add(HYPERION)
        answer.complete(Unit)
        download.await()

        assertNull(membership.fresh())
    }

    @Test
    fun aDownloadThatASignInOvertookKeepsNothing() = runTest(UnconfinedTestDispatcher()) {
        val answer = CompletableDeferred<Unit>()
        api.onList = {
            answer.await()
            listOf(libraryEntry(followedNovel(DUNE)))
        }

        val download = async { repository.getLibrary() }
        account = READER + 1
        answer.complete(Unit)
        download.await()

        assertNull(membership.fresh())
    }

    @Test
    fun anAdditionUnderAnotherAccountNeverReachesTheFirstOnesNovels() = runTest {
        repository.memberIds()
        account = READER + 1
        repository.add(HYPERION)

        account = READER

        assertNull(membership.fresh())
        assertEquals(setOf(DUNE), repository.memberIds().dataOrNull())
        assertEquals(2, downloads)
    }
}
