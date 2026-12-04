package com.novelrealm.mobile.feature.novel.library

import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.CategoryDetailResponse
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.mobile.core.data.library.CategoryRepository
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.core.data.library.shelf
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.HttpURLConnection.HTTP_CONFLICT

private const val NOVEL_ID = 1L
private const val STATUS = "COMPLETED"

private val Novel = followedNovel(id = NOVEL_ID, title = "Dune")
private val Favorites = shelf(id = 5L, name = "Favoris", novels = listOf(Novel))
private val ToReread = shelf(id = 6L, name = "À relire")

class NovelLibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var entries: List<LibraryEntryResponse> = emptyList()
    private var addFailure: Exception? = null
    private val added = mutableListOf<AddLibraryEntryRequest>()
    private val statusUpdates = mutableListOf<ReadingStatus>()

    private val libraryApi = FakeLibraryEntryApi().apply {
        onList = { entries }
        onAdd = { body ->
            addFailure?.let { throw it }
            added += body
            libraryEntry(Novel, body.status ?: ReadingStatus.PLAN_TO_READ)
        }

        onUpdateStatus = { _, body ->
            statusUpdates += body.status
            libraryEntry(Novel, body.status)
        }
    }

    private var categories: List<CategoryDetailResponse> = emptyList()
    private var lastCreatedId = 0L
    private val addedTo = mutableListOf<Long>()
    private val removedFrom = mutableListOf<Long>()

    private val categoryApi = FakeCategoryApi().apply {
        onList = { categories }
        onCreate = { body ->
            lastCreatedId += 1
            shelf(id = lastCreatedId, name = body.name).also { categories = categories + it }
        }

        onAddNovel = { id, _ ->
            addedTo += id
            categories.first { it.id == id }.copy(novels = listOf(Novel))
        }

        onRemoveNovel = { id, _ -> removedFrom += id }
    }

    private val viewModel by lazy {
        NovelLibraryViewModel(NOVEL_ID, LibraryRepository(libraryApi), CategoryRepository(categoryApi))
    }

    @Test
    fun loadFindsTheStatusOfTheNovelAndTheShelves() = runTest {
        entries = listOf(libraryEntry(Novel, ReadingStatus.COMPLETED))
        categories = listOf(Favorites, ToReread)

        val uiState = viewModel.uiState.value

        assertEquals(STATUS, uiState.status)
        assertEquals(setOf(Favorites.id), uiState.shelvedIds)
    }

    @Test
    fun choosingAStatusAddsANovelNotFollowedYet() = runTest {
        viewModel.onAction(NovelLibraryAction.SelectStatus(STATUS))

        assertEquals(listOf(AddLibraryEntryRequest(novelId = NOVEL_ID, status = ReadingStatus.COMPLETED)), added)
        assertEquals(STATUS, viewModel.uiState.value.status)
    }

    @Test
    fun aNovelAlreadyFollowedElsewhereOnlyChangesItsStatus() = runTest {
        addFailure = HttpException(Response.error<Any>(HTTP_CONFLICT, "".toResponseBody()))

        viewModel.onAction(NovelLibraryAction.SelectStatus(STATUS))

        assertEquals(listOf(ReadingStatus.COMPLETED), statusUpdates)
        assertEquals(STATUS, viewModel.uiState.value.status)
    }

    @Test
    fun aFailedAddLeavesTheNovelOutOfTheLibrary() = runTest {
        addFailure = IOException("offline")

        viewModel.onAction(NovelLibraryAction.SelectStatus(STATUS))

        assertNull(viewModel.uiState.value.status)
    }

    @Test
    fun applyingShelvesFollowsTheNovelAndSendsOnlyTheChanges() = runTest {
        categories = listOf(Favorites, ToReread)

        viewModel.onAction(NovelLibraryAction.ApplyShelves(selectedIds = setOf(ToReread.id)))

        assertEquals(ReadingStatus.READING, added.single().status)
        assertEquals(listOf(ToReread.id), addedTo)
        assertEquals(listOf(Favorites.id), removedFrom)
    }

    @Test
    fun aNewShelfHoldsTheNovel() = runTest {
        viewModel.onAction(NovelLibraryAction.CreateShelf(name = "  Au lit  "))

        assertEquals(listOf("Au lit"), viewModel.uiState.value.categories.map { it.name })
        assertEquals(setOf(lastCreatedId), viewModel.uiState.value.shelvedIds)
    }
}
