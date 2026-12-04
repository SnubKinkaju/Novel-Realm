package com.novelrealm.mobile.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.catalog.CategoryDto
import com.novelrealm.mobile.data.remote.dto.library.LibraryEntryDto
import com.novelrealm.mobile.data.remote.dto.library.NovelProgressSummaryDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.catalog.CategoryRepository
import com.novelrealm.mobile.data.repository.catalog.ChapterRepository
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import com.novelrealm.mobile.data.repository.library.ProgressRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [readFractionByNovel] runs from 0 to 1 and feeds the progress bar of each cover. */
data class LibraryUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val entries: List<LibraryEntryDto> = emptyList(),
    val unreadByNovel: Map<Long, Long> = emptyMap(),
    val readFractionByNovel: Map<Long, Float> = emptyMap(),
    val categories: List<CategoryDto> = emptyList(),
)

/**
 * The followed novels and the personal shelves (categories) of the user. The reading status is not changed here but on
 * the novel page, where it is a deliberate choice: the library only filters by it.
 */
class LibraryViewModel(
    private val libraryRepository: LibraryRepository,
    private val progressRepository: ProgressRepository,
    private val categoryRepository: CategoryRepository,
    private val chapterRepository: ChapterRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = it.entries.isEmpty(), error = null) }
            val summary = async { progressRepository.getSummary() }
            val categories = async { categoryRepository.getCategories() }

            when (val library = libraryRepository.getLibrary()) {
                is ApiResult.Success -> {
                    showLibrary(library.data, summary.await().listOrEmpty(), categories.await().listOrEmpty())
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = library.userMessage()) }
            }
        }
    }

    /** The server takes the novel off every shelf too: the shelves drop it here at once, not on the next load. */
    fun removeFromLibrary(novelId: Long) {
        _state.update { state ->
            state.copy(
                entries = state.entries.filterNot { it.novel.id == novelId },
                categories = state.categories.map { shelf ->
                    shelf.copy(novels = shelf.novels.filterNot { it.id == novelId })
                },
            )
        }
        viewModelScope.launch {
            if (libraryRepository.remove(novelId) is ApiResult.Error) refresh()
        }
    }

    /**
     * The library knows covers, not chapters: they are fetched only when this is asked, rather than once per followed
     * novel on every opening. The reload then brings the progress summary that feeds the unread badge and the bar.
     */
    fun markAllRead(novelId: Long) {
        viewModelScope.launch {
            val chapters = chapterRepository.getChapters(novelId).listOrEmpty()
            if (chapters.isEmpty()) return@launch

            progressRepository.markBatch(chapters.map { it.id }, read = true)
            refresh()
        }
    }

    /** Applied at once, unlike the shelf dialog of the novel page: one shelf at a time leaves no draft to confirm. */
    fun toggleShelf(novelId: Long, categoryId: Long) {
        val current = _state.value
        val shelf = current.categories.firstOrNull { it.id == categoryId } ?: return
        val novel = current.entries.firstOrNull { it.novel.id == novelId }?.novel ?: return
        val shelved = shelf.novels.any { it.id == novelId }

        _state.update { state ->
            state.copy(
                categories = state.categories.map { category ->
                    when {
                        category.id != categoryId -> category
                        shelved -> category.copy(novels = category.novels.filterNot { it.id == novelId })
                        else -> category.copy(novels = category.novels + novel)
                    }
                },
            )
        }
        viewModelScope.launch {
            val result = if (shelved) {
                categoryRepository.removeNovel(categoryId, novelId)
            } else {
                categoryRepository.addNovel(categoryId, novelId)
            }
            if (result is ApiResult.Error) refresh()
        }
    }

    fun createShelf(name: String) {
        val trimmed = name.trim().ifEmpty { return }
        viewModelScope.launch {
            val created = categoryRepository.create(trimmed)
            if (created is ApiResult.Success) addShelf(created.data)
        }
    }

    /**
     * Creates a shelf for the novel of the quick actions and files the novel in it, so that the reader need not reopen
     * the sheet to tick the shelf just created. When the filing fails, the shelf shows empty rather than not at all.
     */
    fun createShelfAndAdd(novelId: Long, name: String) {
        val trimmed = name.trim().ifEmpty { return }
        viewModelScope.launch {
            val created = categoryRepository.create(trimmed).dataOrNull() ?: return@launch
            addShelf(categoryRepository.addNovel(created.id, novelId).dataOrNull() ?: created)
        }
    }

    fun renameShelf(id: Long, name: String) {
        val trimmed = name.trim().ifEmpty { return }
        viewModelScope.launch {
            val renamed = categoryRepository.rename(id, trimmed).dataOrNull() ?: return@launch
            _state.update { state ->
                state.copy(categories = state.categories.map { if (it.id == id) renamed else it })
            }
        }
    }

    fun deleteShelf(id: Long) {
        viewModelScope.launch {
            if (categoryRepository.delete(id) is ApiResult.Error) return@launch
            _state.update { state -> state.copy(categories = state.categories.filterNot { it.id == id }) }
        }
    }

    private fun showLibrary(
        entries: List<LibraryEntryDto>,
        summary: List<NovelProgressSummaryDto>,
        categories: List<CategoryDto>,
    ) {
        _state.update {
            it.copy(
                isLoading = false,
                entries = entries,
                unreadByNovel = summary.associate { novel -> novel.novelId to novel.unreadChapters() },
                readFractionByNovel = summary
                    .filter { novel -> novel.totalChapters > 0 }
                    .associate { novel -> novel.novelId to novel.readChapters.toFloat() / novel.totalChapters },
                categories = categories,
            )
        }
    }

    private fun addShelf(shelf: CategoryDto) {
        _state.update { it.copy(categories = it.categories + shelf) }
    }
}

private fun NovelProgressSummaryDto.unreadChapters(): Long = (totalChapters - readChapters).coerceAtLeast(0)

private fun <T> ApiResult<List<T>>.listOrEmpty(): List<T> = dataOrNull().orEmpty()
