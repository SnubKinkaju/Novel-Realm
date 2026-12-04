package com.novelrealm.mobile.feature.library.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.library.CategoryRepository
import com.novelrealm.mobile.core.data.library.LibraryRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STATUS_FILTER_KEY = "statusFilter"

/**
 * The followed novels and the personal shelves (categories) of the user. The reading status is not changed here but on
 * the novel page, where it is a deliberate choice: the library only filters by it.
 */
class LibraryViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val libraryRepository: LibraryRepository,
    private val progressRepository: ProgressRepository,
    private val categoryRepository: CategoryRepository,
    private val chapterRepository: ChapterRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(LibraryUiState(statusFilter = savedStateHandle[STATUS_FILTER_KEY]))
    val uiState: StateFlow<LibraryUiState> = mutableUiState.asStateFlow()

    fun onAction(action: LibraryAction) {
        when (action) {
            LibraryAction.Refresh -> refresh()
            is LibraryAction.FilterByStatus -> filterByStatus(action.status)
            is LibraryAction.ToggleShelf -> toggleShelf(action.novelId, action.shelfId)
            is LibraryAction.MarkAllRead -> markAllRead(action.novelId)
            is LibraryAction.RemoveFromLibrary -> removeFromLibrary(action.novelId)
            is LibraryAction.CreateShelf -> createShelf(action.name)
            is LibraryAction.CreateShelfFor -> createShelfFor(action.novelId, action.name)
            is LibraryAction.RenameShelf -> renameShelf(action.shelfId, action.name)
            is LibraryAction.DeleteShelf -> deleteShelf(action.shelfId)
            is LibraryAction.OpenNovel, LibraryAction.OpenNotifications -> Unit
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            mutableUiState.update { it.reloading() }

            val summary = async { progressRepository.getSummary() }
            val categories = async { categoryRepository.getCategories() }

            when (val library = libraryRepository.getLibrary()) {
                is ApiResult.Success -> mutableUiState.update {
                    it.loaded(library.data, summary.await().listOrEmpty(), categories.await().listOrEmpty())
                }
                is ApiResult.Error -> mutableUiState.update { it.failed(library.userMessage()) }
            }
        }
    }

    private fun filterByStatus(status: String?) {
        savedStateHandle[STATUS_FILTER_KEY] = status
        mutableUiState.update { it.copy(statusFilter = status) }
    }

    private fun removeFromLibrary(novelId: Long) {
        mutableUiState.update { it.withoutNovel(novelId) }
        viewModelScope.launch {
            if (libraryRepository.remove(novelId) is ApiResult.Error) refresh()
        }
    }

    /**
     * The library knows covers, not chapters: they are fetched only when this is asked, rather than once per followed
     * novel on every opening. The reload then brings the progress summary that feeds the unread badge and the bar.
     */
    private fun markAllRead(novelId: Long) {
        viewModelScope.launch {
            val chapters = chapterRepository.getChapters(novelId).listOrEmpty()

            if (chapters.isEmpty()) return@launch

            progressRepository.markBatch(chapters.map { it.id }, read = true)
            refresh()
        }
    }

    /** Applied at once, unlike the shelf dialog of the novel page: one shelf at a time leaves no draft to confirm. */
    private fun toggleShelf(novelId: Long, shelfId: Long) {
        val current = mutableUiState.value
        val shelf = current.categories.firstOrNull { it.id == shelfId } ?: return
        val novel = current.entries.firstOrNull { it.novel.id == novelId }?.novel ?: return
        val shelved = shelf.holds(novelId)

        mutableUiState.update { it.withShelfToggled(novel, shelfId) }
        viewModelScope.launch {
            val result = if (shelved) {
                categoryRepository.removeNovel(shelfId, novelId)
            } else {
                categoryRepository.addNovel(shelfId, novelId)
            }

            if (result is ApiResult.Error) refresh()
        }
    }

    private fun createShelf(name: String) {
        val trimmed = name.trim().ifEmpty { return }
        viewModelScope.launch {
            val created = categoryRepository.create(trimmed)

            if (created is ApiResult.Success) mutableUiState.update { it.withShelf(created.data) }
        }
    }

    /**
     * Files the novel in the shelf just created, so that the reader need not reopen the sheet to tick it. When the
     * filing fails, the shelf shows empty rather than not at all.
     */
    private fun createShelfFor(novelId: Long, name: String) {
        val trimmed = name.trim().ifEmpty { return }
        viewModelScope.launch {
            val created = categoryRepository.create(trimmed).dataOrNull() ?: return@launch
            val filed = categoryRepository.addNovel(created.id, novelId).dataOrNull() ?: created
            mutableUiState.update { it.withShelf(filed) }
        }
    }

    private fun renameShelf(shelfId: Long, name: String) {
        val trimmed = name.trim().ifEmpty { return }
        viewModelScope.launch {
            val renamed = categoryRepository.rename(shelfId, trimmed).dataOrNull() ?: return@launch
            mutableUiState.update { it.withShelfReplaced(renamed) }
        }
    }

    private fun deleteShelf(shelfId: Long) {
        viewModelScope.launch {
            if (categoryRepository.delete(shelfId) is ApiResult.Error) return@launch
            mutableUiState.update { it.withoutShelf(shelfId) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                LibraryViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    libraryRepository = container.libraryRepository,
                    progressRepository = container.progressRepository,
                    categoryRepository = container.categoryRepository,
                    chapterRepository = container.chapterRepository,
                )
            }
        }
    }
}

private fun <T> ApiResult<List<T>>.listOrEmpty(): List<T> = dataOrNull().orEmpty()
