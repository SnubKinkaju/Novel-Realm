package com.novelrealm.mobile.ui.explore.catalog

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.library.FakeLibraryApi
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.library.AddLibraryEntryRequestDto
import com.novelrealm.mobile.data.remote.dto.library.LibraryEntryDto
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

private const val FOLLOWED_ID = 7L
private const val OTHER_ID = 8L

@OptIn(ExperimentalCoroutinesApi::class)
class FollowedNovelsStoreTest {

    private var library: List<LibraryEntryDto> = emptyList()
    private var libraryReads = 0
    private val addition = CompletableDeferred<Result<LibraryEntryDto>>()
    private val removal = CompletableDeferred<Result<Unit>>()
    private val additions = mutableListOf<AddLibraryEntryRequestDto>()
    private val removals = mutableListOf<Long>()

    private val libraryApi = FakeLibraryApi().apply {
        onGetLibrary = {
            libraryReads += 1
            library
        }
        onAdd = { body ->
            additions += body
            addition.await().getOrThrow()
        }
        onRemove = { novelId ->
            removals += novelId
            removal.await().getOrThrow()
        }
    }

    private fun TestScope.followedNovels() =
        FollowedNovelsStore(LibraryRepository(libraryApi), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

    @Test
    fun refreshingReadsTheLibrary() = runTest {
        library = listOf(entry(FOLLOWED_ID))
        val followedNovels = followedNovels()

        followedNovels.refresh()

        assertEquals(setOf(FOLLOWED_ID), followedNovels.ids.value)
    }

    @Test
    fun theFirstReturnIsTheFirstShowingAndReadsNothing() = runTest {
        val followedNovels = followedNovels()

        followedNovels.refreshOnReturn()
        assertEquals(0, libraryReads)

        followedNovels.refreshOnReturn()
        assertEquals(1, libraryReads)
    }

    @Test
    fun theHeartFillsBeforeTheServerAnswers() = runTest {
        val followedNovels = followedNovels()

        followedNovels.ids.test {
            assertEquals(emptySet<Long>(), awaitItem())

            followedNovels.toggle(OTHER_ID)

            assertEquals(setOf(OTHER_ID), awaitItem())
            addition.complete(Result.success(entry(OTHER_ID)))
            expectNoEvents()
        }
        assertEquals(listOf(AddLibraryEntryRequestDto(novelId = OTHER_ID)), additions)
    }

    @Test
    fun aFailedToggleReloadsTheServersTruth() = runTest {
        library = listOf(entry(FOLLOWED_ID))
        val followedNovels = followedNovels()
        followedNovels.refresh()

        followedNovels.toggle(FOLLOWED_ID)
        assertEquals(emptySet<Long>(), followedNovels.ids.value)
        removal.complete(Result.failure(IOException("timeout")))

        assertEquals(setOf(FOLLOWED_ID), followedNovels.ids.value)
        assertEquals(listOf(FOLLOWED_ID), removals)
    }

    private fun entry(novelId: Long) = LibraryEntryDto(novel = NovelDto(id = novelId, title = "Roman $novelId"))
}
