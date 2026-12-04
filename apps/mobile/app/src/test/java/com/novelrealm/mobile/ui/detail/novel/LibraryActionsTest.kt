package com.novelrealm.mobile.ui.detail.novel

import com.novelrealm.mobile.data.remote.api.catalog.FakeCategoryApi
import com.novelrealm.mobile.data.remote.api.library.FakeLibraryApi
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.library.AddLibraryEntryRequestDto
import com.novelrealm.mobile.data.remote.dto.library.LibraryEntryDto
import com.novelrealm.mobile.data.repository.catalog.CategoryRepository
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.ui.novel.ReadingStatus
import java.io.IOException
import java.net.HttpURLConnection.HTTP_CONFLICT
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

private const val NOVEL_ID = 1L
private const val STATUS = "COMPLETED"

private val Novel = NovelDto(id = NOVEL_ID, title = "Dune")
private val Favorites = CategoryDto(id = 5L, name = "Favoris", novels = listOf(Novel))
private val ToReread = CategoryDto(id = 6L, name = "À relire")

class LibraryActionsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var entries: List<LibraryEntryDto> = emptyList()
    private var addFailure: Exception? = null
    private val added = mutableListOf<AddLibraryEntryRequestDto>()
    private val statusUpdates = mutableListOf<String>()

    private val libraryApi = FakeLibraryApi().apply {
        onGetLibrary = { entries }
        onAdd = { body ->
            addFailure?.let { throw it }
            added += body
            LibraryEntryDto(novel = Novel, status = body.status.orEmpty())
        }
        onUpdateStatus = { _, body ->
            statusUpdates += body.status
            LibraryEntryDto(novel = Novel, status = body.status)
        }
    }

    private var categories: List<CategoryDto> = emptyList()
    private var lastCreatedId = 0L
    private val addedTo = mutableListOf<Long>()
    private val removedFrom = mutableListOf<Long>()

    private val categoryApi = FakeCategoryApi().apply {
        onGetCategories = { categories }
        onCreate = { body ->
            lastCreatedId += 1
            CategoryDto(id = lastCreatedId, name = body.name).also { categories = categories + it }
        }
        onAddNovel = { id, _ ->
            addedTo += id
            categories.first { it.id == id }.copy(novels = listOf(Novel))
        }
        onRemoveNovel = { id, _ -> removedFrom += id }
    }
    private val state = MutableStateFlow(
        NovelDetailUiState(isLoading = false, novel = NovelDetailDto(id = NOVEL_ID, title = "Dune")),
    )

    private val actions = LibraryActions(
        novelId = NOVEL_ID,
        repositories = LibraryRepositories(LibraryRepository(libraryApi), CategoryRepository(categoryApi)),
        state = state,
        scope = CoroutineScope(mainDispatcherRule.dispatcher),
    )

    @Test
    fun loadFindsTheStatusOfTheNovelAndTheShelves() = runTest {
        entries = listOf(LibraryEntryDto(novel = Novel, status = STATUS))
        categories = listOf(Favorites, ToReread)

        actions.load()

        assertEquals(STATUS, state.value.libraryStatus)
        assertEquals(setOf(Favorites.id), state.value.shelvedCategoryIds)
    }

    @Test
    fun choosingAStatusAddsANovelNotFollowedYet() = runTest {
        actions.setLibraryStatus(STATUS)

        assertEquals(listOf(AddLibraryEntryRequestDto(novelId = NOVEL_ID, status = STATUS)), added)
        assertEquals(STATUS, state.value.libraryStatus)
    }

    @Test
    fun aNovelAlreadyFollowedElsewhereOnlyChangesItsStatus() = runTest {
        addFailure = HttpException(Response.error<Any>(HTTP_CONFLICT, "".toResponseBody()))

        actions.setLibraryStatus(STATUS)

        assertEquals(listOf(STATUS), statusUpdates)
        assertEquals(STATUS, state.value.libraryStatus)
    }

    @Test
    fun aFailedAddLeavesTheNovelOutOfTheLibrary() = runTest {
        addFailure = IOException("offline")

        actions.setLibraryStatus(STATUS)

        assertNull(state.value.libraryStatus)
    }

    @Test
    fun applyingShelvesFollowsTheNovelAndSendsOnlyTheChanges() = runTest {
        categories = listOf(Favorites, ToReread)
        state.value = state.value.copy(categories = categories)

        actions.applyShelves(selectedIds = setOf(ToReread.id))

        assertEquals(ReadingStatus.READING.id, added.single().status)
        assertEquals(listOf(ToReread.id), addedTo)
        assertEquals(listOf(Favorites.id), removedFrom)
    }

    @Test
    fun aNewShelfHoldsTheNovel() = runTest {
        actions.createShelfAndAdd(name = "  Au lit  ")

        assertEquals(listOf("Au lit"), state.value.categories.map { it.name })
        assertEquals(setOf(lastCreatedId), state.value.shelvedCategoryIds)
    }
}
