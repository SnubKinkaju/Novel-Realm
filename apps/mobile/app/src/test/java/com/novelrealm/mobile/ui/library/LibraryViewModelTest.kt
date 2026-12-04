package com.novelrealm.mobile.ui.library

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.catalog.FakeCategoryApi
import com.novelrealm.mobile.data.remote.api.catalog.FakeChapterApi
import com.novelrealm.mobile.data.remote.api.library.FakeLibraryApi
import com.novelrealm.mobile.data.remote.api.library.FakeProgressApi
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.library.BatchMarkChaptersReadRequestDto
import com.novelrealm.mobile.data.remote.dto.library.LibraryEntryDto
import com.novelrealm.mobile.data.remote.dto.library.NovelProgressSummaryDto
import com.novelrealm.mobile.data.repository.catalog.CategoryRepository
import com.novelrealm.mobile.data.repository.catalog.ChapterRepository
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import com.novelrealm.mobile.data.repository.library.ProgressRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val DUNE = NovelDto(id = 1, title = "Dune")
private val SOLARIS = NovelDto(id = 2, title = "Solaris")
private val FAVORITES = CategoryDto(id = 10, name = "Favoris", novels = listOf(DUNE))
private const val UNREACHABLE = "Impossible de joindre le serveur. Vérifie ta connexion."

class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var summary = emptyList<NovelProgressSummaryDto>()
    private var chapters = emptyList<ChapterDto>()
    private val failing = mutableSetOf<String>()
    private val removedFromLibrary = mutableListOf<Long>()
    private val batches = mutableListOf<BatchMarkChaptersReadRequestDto>()
    private val shelfChanges = mutableListOf<String>()
    private val createdNames = mutableListOf<String>()
    private var libraryLoads = 0
    private val categories = mutableListOf(FAVORITES)
    private var nextCategoryId = 100L

    private val libraryApi = FakeLibraryApi().apply {
        onGetLibrary = {
            failIfAsked("getLibrary")
            libraryLoads += 1
            listOf(LibraryEntryDto(DUNE), LibraryEntryDto(SOLARIS))
        }
        onRemove = { novelId ->
            failIfAsked("remove")
            removedFromLibrary += novelId
        }
    }
    private val progressApi = FakeProgressApi().apply {
        onGetSummary = { summary }
        onMarkBatch = { body ->
            batches += body
            emptyList()
        }
    }
    private val categoryApi = FakeCategoryApi().apply {
        onGetCategories = { categories.toList() }
        onCreate = { body ->
            createdNames += body.name
            CategoryDto(id = nextCategoryId++, name = body.name).also { categories += it }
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
    private val chapterApi = FakeChapterApi().apply { onGetChaptersByNovel = { chapters } }

    private val viewModel = LibraryViewModel(
        LibraryRepository(libraryApi),
        ProgressRepository(progressApi),
        CategoryRepository(categoryApi),
        ChapterRepository(chapterApi),
    )

    @Test
    fun refreshShowsTheLibraryWithItsUnreadCountsAndProgress() = runTest {
        summary = listOf(
            NovelProgressSummaryDto(novelId = DUNE.id, totalChapters = 10, readChapters = 4),
            NovelProgressSummaryDto(novelId = SOLARIS.id, totalChapters = 0, readChapters = 0),
        )

        viewModel.state.test {
            assertTrue(awaitItem().isLoading)
            viewModel.refresh()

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

        viewModel.refresh()

        assertFalse(viewModel.state.value.isLoading)
        assertEquals(UNREACHABLE, viewModel.state.value.error)
    }

    @Test
    fun removingANovelTakesItOffItsShelvesAtOnce() = runTest {
        viewModel.refresh()

        viewModel.removeFromLibrary(DUNE.id)

        assertEquals(listOf(SOLARIS), viewModel.state.value.entries.map { it.novel })
        assertEquals(emptyList<NovelDto>(), viewModel.state.value.categories.single().novels)
        assertEquals(listOf(DUNE.id), removedFromLibrary)
    }

    @Test
    fun aRefusedRemovalReloadsTheLibrary() = runTest {
        viewModel.refresh()
        failing += "remove"

        viewModel.removeFromLibrary(DUNE.id)

        assertEquals(2, libraryLoads)
        assertEquals(listOf(DUNE, SOLARIS), viewModel.state.value.entries.map { it.novel })
    }

    @Test
    fun markAllReadMarksEveryChapterOfTheNovelThenReloads() = runTest {
        chapters = listOf(ChapterDto(11, DUNE.id, 1), ChapterDto(12, DUNE.id, 2))

        viewModel.markAllRead(DUNE.id)

        assertEquals(listOf(BatchMarkChaptersReadRequestDto(listOf(11L, 12L), read = true)), batches)
        assertEquals(1, libraryLoads)
    }

    @Test
    fun markAllReadOnANovelWithoutChaptersSendsNothing() = runTest {
        viewModel.markAllRead(DUNE.id)

        assertTrue(batches.isEmpty())
        assertEquals(0, libraryLoads)
    }

    @Test
    fun toggleShelfFilesTheNovelThenTakesItOff() = runTest {
        viewModel.refresh()

        viewModel.toggleShelf(SOLARIS.id, FAVORITES.id)
        assertEquals(listOf(DUNE, SOLARIS), viewModel.state.value.categories.single().novels)

        viewModel.toggleShelf(SOLARIS.id, FAVORITES.id)
        assertEquals(listOf(DUNE), viewModel.state.value.categories.single().novels)
        assertEquals(listOf("add ${SOLARIS.id}", "remove ${SOLARIS.id}"), shelfChanges)
    }

    @Test
    fun aRefusedFilingReloadsTheShelvesOfTheServer() = runTest {
        viewModel.refresh()
        failing += "addNovel"

        viewModel.toggleShelf(SOLARIS.id, FAVORITES.id)

        assertEquals(2, libraryLoads)
        assertEquals(listOf(DUNE), viewModel.state.value.categories.single().novels)
    }

    @Test
    fun aShelfCreatedForANovelShowsWithTheNovelOnIt() = runTest {
        viewModel.refresh()

        viewModel.createShelfAndAdd(SOLARIS.id, "  À relire ")

        val created = viewModel.state.value.categories.last()
        assertEquals("À relire", created.name)
        assertEquals(listOf(SOLARIS.id), created.novels.map { it.id })
    }

    @Test
    fun aShelfWhoseFilingFailedStillShowsEmpty() = runTest {
        viewModel.refresh()
        failing += "addNovel"

        viewModel.createShelfAndAdd(SOLARIS.id, "À relire")

        val created = viewModel.state.value.categories.last()
        assertEquals("À relire", created.name)
        assertTrue(created.novels.isEmpty())
    }

    @Test
    fun aBlankNameCreatesNoShelf() = runTest {
        viewModel.createShelf("   ")

        assertTrue(createdNames.isEmpty())
    }

    @Test
    fun renameThenDeleteChangeTheShelfInPlace() = runTest {
        viewModel.refresh()

        viewModel.renameShelf(FAVORITES.id, "Préférés")
        assertEquals("Préférés", viewModel.state.value.categories.single().name)

        viewModel.deleteShelf(FAVORITES.id)
        assertTrue(viewModel.state.value.categories.isEmpty())
    }

    private fun failIfAsked(operation: String) {
        if (operation in failing) throw IOException("offline")
    }
}
