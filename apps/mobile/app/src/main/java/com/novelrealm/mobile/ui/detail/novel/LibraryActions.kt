package com.novelrealm.mobile.ui.detail.novel

import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.repository.catalog.CategoryRepository
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import com.novelrealm.mobile.ui.novel.ReadingStatus
import java.net.HttpURLConnection.HTTP_CONFLICT
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryRepositories(
    val library: LibraryRepository,
    val category: CategoryRepository,
)

class LibraryActions(
    private val novelId: Long,
    private val repositories: LibraryRepositories,
    private val state: MutableStateFlow<NovelDetailUiState>,
    private val scope: CoroutineScope,
) {

    suspend fun load() = coroutineScope {
        val library = async { repositories.library.getLibrary() }
        val categories = async { repositories.category.getCategories() }

        val status = library.await().dataOrNull()?.firstOrNull { it.novel.id == novelId }?.status
        val shelves = categories.await().dataOrNull().orEmpty()
        state.update { it.copy(libraryStatus = status, categories = shelves) }
    }

    fun setLibraryStatus(status: String) {
        val wasInLibrary = state.value.inLibrary

        state.update { it.copy(libraryStatus = status) }
        scope.launch {
            val result = if (wasInLibrary) {
                repositories.library.updateStatus(novelId, status)
            } else {
                repositories.library.add(novelId, status)
            }
            if (result is ApiResult.Error) recoverStatus(result, status, wasInLibrary)
        }
    }

    fun removeFromLibrary() {
        scope.launch {
            if (repositories.library.remove(novelId) is ApiResult.Success) {
                state.update { it.copy(libraryStatus = null) }
            }
        }
    }

    /**
     * Applies the shelves confirmed in the dialog: one call per shelf that changed, then a reload of the shelves, which
     * is safer than patching the state after parallel calls. Shelving a novel implies following it.
     */
    fun applyShelves(selectedIds: Set<Long>) {
        if (!state.value.inLibrary) setLibraryStatus(ReadingStatus.READING.id)

        val categories = state.value.categories
        val toAdd = categories.filter { it.id in selectedIds && !it.holds(novelId) }
        val toRemove = categories.filter { it.id !in selectedIds && it.holds(novelId) }
        if (toAdd.isEmpty() && toRemove.isEmpty()) return

        scope.launch {
            toAdd.map { async { repositories.category.addNovel(it.id, novelId) } }.awaitAll()
            toRemove.map { async { repositories.category.removeNovel(it.id, novelId) } }.awaitAll()
            repositories.category.getCategories().dataOrNull()?.let { shelves ->
                state.update { it.copy(categories = shelves) }
            }
        }
    }

    /** Creates a shelf holding the novel. When the novel cannot be added, the shelf still appears, empty. */
    fun createShelfAndAdd(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return

        scope.launch {
            val created = repositories.category.create(trimmed).dataOrNull() ?: return@launch
            val shelf = repositories.category.addNovel(created.id, novelId).dataOrNull() ?: created
            state.update { it.copy(categories = it.categories + shelf) }
        }
    }

    /** A conflict means the novel was already followed, from another screen: its status alone has to change. */
    private suspend fun recoverStatus(error: ApiResult.Error, status: String, wasInLibrary: Boolean) {
        when {
            error.code == HTTP_CONFLICT -> repositories.library.updateStatus(novelId, status)
            !wasInLibrary -> state.update { it.copy(libraryStatus = null) }
        }
    }
}
