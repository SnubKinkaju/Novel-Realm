package com.novelrealm.mobile.feature.novel.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.mobile.core.data.library.CategoryRepository
import com.novelrealm.mobile.core.data.library.LibraryRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.HttpURLConnection.HTTP_CONFLICT

/** The place of the novel in the user's library: its reading status, and the shelves (categories) that hold it. */
class NovelLibraryViewModel(
    private val novelId: Long,
    private val libraryRepository: LibraryRepository,
    private val categoryRepository: CategoryRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(NovelLibraryUiState(novelId = novelId))
    val uiState: StateFlow<NovelLibraryUiState> = mutableUiState.asStateFlow()

    init {
        load()
    }

    fun onAction(action: NovelLibraryAction) {
        when (action) {
            is NovelLibraryAction.SelectStatus -> selectStatus(action.status)
            is NovelLibraryAction.ApplyShelves -> applyShelves(action.selectedIds)
            is NovelLibraryAction.CreateShelf -> createShelf(action.name)
            NovelLibraryAction.RemoveFromLibrary -> removeFromLibrary()
        }
    }

    private fun load() {
        viewModelScope.launch {
            val library = async { libraryRepository.getLibrary() }
            val categories = async { categoryRepository.getCategories() }

            val status = library.await().dataOrNull()?.firstOrNull { it.novel.id == novelId }?.status?.value
            val shelves = categories.await().dataOrNull().orEmpty()
            mutableUiState.update { it.copy(status = status, categories = shelves) }
        }
    }

    private fun selectStatus(status: String) {
        val wasInLibrary = mutableUiState.value.inLibrary
        val readingStatus = ReadingStatus.valueOf(status)

        mutableUiState.update { it.copy(status = status) }
        viewModelScope.launch {
            val result = if (wasInLibrary) {
                libraryRepository.updateStatus(novelId, readingStatus)
            } else {
                libraryRepository.add(novelId, readingStatus)
            }

            if (result is ApiResult.Error) recoverStatus(result, readingStatus, wasInLibrary)
        }
    }

    /** A conflict means the novel was already followed, from another screen: its status alone has to change. */
    private suspend fun recoverStatus(error: ApiResult.Error, status: ReadingStatus, wasInLibrary: Boolean) {
        when {
            error.code == HTTP_CONFLICT -> libraryRepository.updateStatus(novelId, status)
            !wasInLibrary -> mutableUiState.update { it.copy(status = null) }
        }
    }

    private fun removeFromLibrary() {
        viewModelScope.launch {
            if (libraryRepository.remove(novelId) is ApiResult.Success) {
                mutableUiState.update { it.copy(status = null) }
            }
        }
    }

    /**
     * One call per shelf that changed, then a reload of the shelves, which is safer than patching the state after
     * parallel calls. Shelving a novel implies following it.
     */
    private fun applyShelves(selectedIds: Set<Long>) {
        if (!mutableUiState.value.inLibrary) selectStatus(ReadingStatus.READING.value)

        val categories = mutableUiState.value.categories
        val toAdd = categories.filter { it.id in selectedIds && !it.holds(novelId) }
        val toRemove = categories.filter { it.id !in selectedIds && it.holds(novelId) }

        if (toAdd.isEmpty() && toRemove.isEmpty()) return

        viewModelScope.launch {
            toAdd.map { async { categoryRepository.addNovel(it.id, novelId) } }.awaitAll()
            toRemove.map { async { categoryRepository.removeNovel(it.id, novelId) } }.awaitAll()
            categoryRepository.getCategories().dataOrNull()?.let { shelves ->
                mutableUiState.update { it.copy(categories = shelves) }
            }
        }
    }

    /** When the novel cannot be added to the new shelf, the shelf still appears, empty. */
    private fun createShelf(name: String) {
        val trimmed = name.trim()

        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            val created = categoryRepository.create(trimmed).dataOrNull() ?: return@launch
            val shelf = categoryRepository.addNovel(created.id, novelId).dataOrNull() ?: created
            mutableUiState.update { it.withShelf(shelf) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                NovelLibraryViewModel(
                    novelId = createSavedStateHandle().toRoute<NovelDetailRoute>().novelId,
                    libraryRepository = container.libraryRepository,
                    categoryRepository = container.categoryRepository,
                )
            }
        }
    }
}
