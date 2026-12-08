package com.novelrealm.mobile.core.data.library.entry

import com.novelrealm.client.model.LibraryBrowseSort
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.LibrarySortDirection
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.network.dataOrNull
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryBrowseRepositoryTest {
    private val api = LibraryScreenApiStub()
    private val repository = LibraryBrowseRepository(api, api, api, api::resume)
    private val first = LibraryItemResponse("date", emptyList(), "member", followedNovel(1),
        0, ReadingStatus.READING, 2)
    private val second = first.copy(novel = followedNovel(2))
    private val last = first.copy(novel = followedNovel(3), readChapters = 2)

    @Test
    fun theServerSortsInTheChosenDirectionWithTheShuffleSeed() = runTest {
        api.pages = listOf(listOf(first, second), listOf(last))

        val criteria = LibraryCriteria(sort = LibraryBrowseSort.RANDOM, seed = 7, page = 1)
        val result = repository.refreshItems(criteria).dataOrNull()?.items

        assertEquals(listOf(1L, 2L, 3L), result?.content?.map { it.novel.id })
        assertEquals(Triple(LibraryBrowseSort.RANDOM, LibrarySortDirection.ASCENDING, 7), api.sort)
        repository.items(criteria.copy(sort = LibraryBrowseSort.LAST_READ, descending = true))
        assertEquals(Triple(LibraryBrowseSort.LAST_READ, LibrarySortDirection.DESCENDING, 7), api.sort)
    }

    @Test
    fun aRandomNovelUnderAFilterOfTheDeviceIsDrawnOnlyAmongTheNovelsItKeeps() = runTest {
        api.pages = listOf(listOf(first, second), listOf(last))

        val drawn = List(10) { repository.randomNovel(LibraryCriteria()) { item -> item.novel.id == 3L }.dataOrNull() }

        assertEquals(setOf(3L), drawn.toSet())
        assertEquals(null, repository.randomNovel(LibraryCriteria()) { false }.dataOrNull())
    }

    @Test
    fun excludingUnreadChaptersFindsCompletedNovelsBeyondTheFirstPage() = runTest {
        api.pages = listOf(listOf(first, second), listOf(last))

        val result = repository.items(LibraryCriteria(excludeUnread = true)).dataOrNull()?.items

        assertEquals(listOf(last), result?.content)
        assertEquals(1L, result?.totalElements)
        assertEquals(1, result?.totalPages)
    }
}
