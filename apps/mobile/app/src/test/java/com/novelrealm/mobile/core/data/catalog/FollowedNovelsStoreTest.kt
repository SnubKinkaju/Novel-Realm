package com.novelrealm.mobile.core.data.catalog

import app.cash.turbine.test
import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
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

    private var library: () -> List<LibraryEntryResponse> = { emptyList() }
    private val addition = CompletableDeferred<Result<LibraryEntryResponse>>()
    private val removal = CompletableDeferred<Result<Unit>>()
    private val additions = mutableListOf<AddLibraryEntryRequest>()
    private val removals = mutableListOf<Long>()

    private val followedNovels = FollowedNovelsStore(
        LibraryRepository(
            FakeLibraryEntryApi().apply {
                onList = { library() }
                onAdd = { body ->
                    additions += body
                    addition.await().getOrThrow()
                }

                onRemove = { novelId ->
                    removals += novelId
                    removal.await().getOrThrow()
                }
            },
        ),
    )

    private fun TestScope.toggleInBackground(novelId: Long) =
        launch(UnconfinedTestDispatcher(testScheduler)) { followedNovels.toggle(novelId) }

    @Test
    fun refreshingReadsTheLibrary() = runTest {
        library = { listOf(entry(FOLLOWED_ID)) }

        followedNovels.refresh()

        assertEquals(setOf(FOLLOWED_ID), followedNovels.ids.value)
    }

    @Test
    fun aFailedReadKeepsTheHeartsShown() = runTest {
        library = { listOf(entry(FOLLOWED_ID)) }
        followedNovels.refresh()

        library = { throw IOException("timeout") }
        followedNovels.refresh()

        assertEquals(setOf(FOLLOWED_ID), followedNovels.ids.value)
    }

    @Test
    fun theHeartFillsBeforeTheServerAnswers() = runTest {
        followedNovels.ids.test {
            assertEquals(emptySet<Long>(), awaitItem())

            toggleInBackground(OTHER_ID)

            assertEquals(setOf(OTHER_ID), awaitItem())
            addition.complete(Result.success(entry(OTHER_ID)))
            expectNoEvents()
        }

        assertEquals(listOf(AddLibraryEntryRequest(novelId = OTHER_ID)), additions)
    }

    @Test
    fun aFailedToggleReloadsTheServersTruth() = runTest {
        library = { listOf(entry(FOLLOWED_ID)) }
        followedNovels.refresh()

        val toggle = toggleInBackground(FOLLOWED_ID)
        assertEquals(emptySet<Long>(), followedNovels.ids.value)
        removal.complete(Result.failure(IOException("timeout")))
        toggle.join()

        assertEquals(setOf(FOLLOWED_ID), followedNovels.ids.value)
        assertEquals(listOf(FOLLOWED_ID), removals)
    }

    private fun entry(novelId: Long) = libraryEntry(followedNovel(novelId))
}
