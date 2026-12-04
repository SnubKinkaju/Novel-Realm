package com.novelrealm.mobile.feature.library.overview

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.novelrealm.client.model.BatchMarkChaptersReadRequest
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelProgressSummaryResponse
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.library.CategoryRepository
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.core.data.library.shelf
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.ui.novel.ReadingStatus
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private val DUNE = followedNovel(id = 1, title = "Dune")
private val SOLARIS = followedNovel(id = 2, title = "Solaris")
private val FAVORITES = shelf(id = 10, name = "Favoris", novels = listOf(DUNE))
private const val UNREACHABLE = "Impossible de joindre le serveur. Vérifie ta connexion."

class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var summary = emptyList<NovelProgressSummaryResponse>()
    private var chapters = emptyList<ChapterResponse>()
    private val failing = mutableSetOf<String>()
    private val removedFromLibrary = mutableListOf<Long>()
    private val batches = mutableListOf<BatchMarkChaptersReadRequest>()
    private val shelfChanges = mutableListOf<String>()
    private val createdNames = mutableListOf<String>()
    private var libraryLoads = 0
    private val categories = mutableListOf(FAVORITES)
    private var nextCategoryId = 100L

    private val libraryApi = FakeLibraryEntryApi().apply {
        onList = {
            failIfAsked("getLibrary")
            libraryLoads += 1
            listOf(libraryEntry(DUNE), libraryEntry(SOLARIS))
        }

        onRemove = { novelId ->
            failIfAsked("remove")
            removedFromLibrary += novelId
        }
    }

    private val progressApi = FakeChapterProgressApi().apply {
        onSummary = { summary }
        onSetReadBatch = { body ->
            batches += body
            emptyList()
        }
    }

    private val categoryApi = FakeCategoryApi().apply {
        onList = { categories.toList() }
        onCreate = { body ->
            createdNames += body.name
            shelf(id = nextCategoryId++, name = body.name).also { categories += it }
        }

        onRename = { id, body -> categories.first { it.id == id }.copy(name = body.name) }
        onDelete = { id -> categories.removeAll { it.id == id } }
        onAddNovel = { id, body ->
            failIfAsked("addNovel")
            shelfChanges += "add ${body.novelId}"

            val novel = listOf(DUNE, SOLARIS).first { it.id == body.novelId }
            categories.first { it.id == id }.let { it.copy(novels = it.novels + novel) }
        }

        onRemoveNovel = { _, novelId -> shelfChanges += "remove $novelId" }
    }

    private val chapterApi = FakeChapterApi().apply { onFindAllByNovel = { chapters } }

    private val savedState = SavedStateHandle()
    private val viewModel = newViewModel()

    @Test
    fun refreshShowsTheLibraryWithItsUnreadCountsAndProgress() = runTest {
        summary = listOf(
            NovelProgressSummaryResponse(novelId = DUNE.id, totalChapters = 10, readChapters = 4),
            NovelProgressSummaryResponse(novelId = SOLARIS.id, totalChapters = 0, readChapters = 0),
        )

        viewModel.uiState.test {
            assertTrue(awaitItem().isLoading)
            viewModel.onAction(LibraryAction.Refresh)

            val loaded = awaitItem()
            assertFalse(loaded.isLoading)
            assertEquals(listOf(DUNE, SOLARIS), loaded.entries.map { it.novel })
            assertEquals(mapOf(DUNE.id to 6L, SOLARIS.id to 0L), loaded.unreadByNovel)
            assertEquals(mapOf(DUNE.id to 0.4f), loaded.readFractionByNovel)
            assertEquals(listOf(FAVORITES), loaded.categories)
        }
    }

    @Test
    fun anUnreachableServerShowsWhyInPlaceOfTheLibrary() = runTest {
        failing += "getLibrary"

        viewModel.onAction(LibraryAction.Refresh)

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(UNREACHABLE, viewModel.uiState.value.error)
    }

    @Test
    fun removingANovelTakesItOffItsShelvesAtOnce() = runTest {
        viewModel.onAction(LibraryAction.Refresh)

        viewModel.onAction(LibraryAction.RemoveFromLibrary(DUNE.id))

        assertEquals(listOf(SOLARIS), viewModel.uiState.value.entries.map { it.novel })
        assertEquals(emptyList<NovelResponse>(), viewModel.uiState.value.categories.single().novels)
        assertEquals(listOf(DUNE.id), removedFromLibrary)
    }

    @Test
    fun aRefusedRemovalReloadsTheLibrary() = runTest {
        viewModel.onAction(LibraryAction.Refresh)
        failing += "remove"

        viewModel.onAction(LibraryAction.RemoveFromLibrary(DUNE.id))

        assertEquals(2, libraryLoads)
        assertEquals(listOf(DUNE, SOLARIS), viewModel.uiState.value.entries.map { it.novel })
    }

    @Test
    fun markAllReadMarksEveryChapterOfTheNovelThenReloads() = runTest {
        chapters = listOf(chapterResponse(11, DUNE.id, 1), chapterResponse(12, DUNE.id, 2))

        viewModel.onAction(LibraryAction.MarkAllRead(DUNE.id))

        assertEquals(listOf(BatchMarkChaptersReadRequest(listOf(11L, 12L), read = true)), batches)
        assertEquals(1, libraryLoads)
    }

    @Test
    fun markAllReadOnANovelWithoutChaptersSendsNothing() = runTest {
        viewModel.onAction(LibraryAction.MarkAllRead(DUNE.id))

        assertTrue(batches.isEmpty())
        assertEquals(0, libraryLoads)
    }

    @Test
    fun toggleShelfFilesTheNovelThenTakesItOff() = runTest {
        viewModel.onAction(LibraryAction.Refresh)

        viewModel.onAction(LibraryAction.ToggleShelf(SOLARIS.id, FAVORITES.id))
        assertEquals(listOf(DUNE, SOLARIS), viewModel.uiState.value.categories.single().novels)

        viewModel.onAction(LibraryAction.ToggleShelf(SOLARIS.id, FAVORITES.id))
        assertEquals(listOf(DUNE), viewModel.uiState.value.categories.single().novels)
        assertEquals(listOf("add ${SOLARIS.id}", "remove ${SOLARIS.id}"), shelfChanges)
    }

    @Test
    fun aRefusedFilingReloadsTheShelvesOfTheServer() = runTest {
        viewModel.onAction(LibraryAction.Refresh)
        failing += "addNovel"

        viewModel.onAction(LibraryAction.ToggleShelf(SOLARIS.id, FAVORITES.id))

        assertEquals(2, libraryLoads)
        assertEquals(listOf(DUNE), viewModel.uiState.value.categories.single().novels)
    }

    @Test
    fun aShelfCreatedForANovelShowsWithTheNovelOnIt() = runTest {
        viewModel.onAction(LibraryAction.Refresh)

        viewModel.onAction(LibraryAction.CreateShelfFor(SOLARIS.id, "  À relire "))

        val created = viewModel.uiState.value.categories.last()
        assertEquals("À relire", created.name)
        assertEquals(listOf(SOLARIS.id), created.novels.map { it.id })
    }

    @Test
    fun aShelfWhoseFilingFailedStillShowsEmpty() = runTest {
        viewModel.onAction(LibraryAction.Refresh)
        failing += "addNovel"

        viewModel.onAction(LibraryAction.CreateShelfFor(SOLARIS.id, "À relire"))

        val created = viewModel.uiState.value.categories.last()
        assertEquals("À relire", created.name)
        assertTrue(created.novels.isEmpty())
    }

    @Test
    fun aBlankNameCreatesNoShelf() = runTest {
        viewModel.onAction(LibraryAction.CreateShelf("   "))

        assertTrue(createdNames.isEmpty())
    }

    @Test
    fun renameThenDeleteChangeTheShelfInPlace() = runTest {
        viewModel.onAction(LibraryAction.Refresh)

        viewModel.onAction(LibraryAction.RenameShelf(FAVORITES.id, "Préférés"))
        assertEquals("Préférés", viewModel.uiState.value.categories.single().name)

        viewModel.onAction(LibraryAction.DeleteShelf(FAVORITES.id))
        assertTrue(viewModel.uiState.value.categories.isEmpty())
    }

    @Test
    fun theStatusFilterOutlivesTheViewModel() = runTest {
        viewModel.onAction(LibraryAction.FilterByStatus(ReadingStatus.COMPLETED.id))

        assertEquals(ReadingStatus.COMPLETED.id, viewModel.uiState.value.statusFilter)
        assertEquals(ReadingStatus.COMPLETED.id, newViewModel().uiState.value.statusFilter)
    }

    private fun newViewModel() = LibraryViewModel(
        savedState,
        LibraryRepository(libraryApi),
        ProgressRepository(progressApi),
        CategoryRepository(categoryApi),
        ChapterRepository(chapterApi),
    )

    private fun failIfAsked(operation: String) {
        if (operation in failing) throw IOException("offline")
    }
}
