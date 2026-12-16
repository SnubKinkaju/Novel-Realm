package com.novelrealm.mobile.feature.profile.ownshelf

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.library.shelf.LibraryShelfRepository
import com.novelrealm.mobile.core.data.novel.LibraryNovel
import com.novelrealm.mobile.core.data.novel.asNovelCover
import com.novelrealm.mobile.core.data.novel.fetchable
import com.novelrealm.mobile.di.appContainer
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

private const val MOSAIC_COVERS = 4

/**
 * The member's own shelves on their profile, read from the categories of the library on the phone: the server's copy
 * is only what the other members see.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OwnShelvesViewModel(shelfRepository: LibraryShelfRepository) : ViewModel() {

    private val loaded = MutableStateFlow(false)

    val uiState: StateFlow<OwnShelvesUiState> = loaded.flatMapLatest { load ->
        if (!load) return@flatMapLatest emptyFlow()

        combine(shelfRepository.categories(), shelfRepository.favorites()) { categories, favorites ->
            OwnShelvesUiState(isLoading = false, shelves = ownShelves(categories, favorites))
        }.flowOn(shelfRepository.computation)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), OwnShelvesUiState())

    fun onAction(action: OwnShelvesAction) {
        when (action) {
            OwnShelvesAction.Load -> loaded.value = true
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { OwnShelvesViewModel(appContainer().library.shelfRepository) }
        }
    }
}

/**
 * The categories in the member's order, the default one first and only while it holds a novel, as Mihon's library
 * shows it; each with its novels last added first. The default category has no name: the screen names it.
 */
internal fun ownShelves(categories: List<Category>, favorites: List<LibraryNovel>): List<OwnShelf> {
    val byCategory = favorites.sortedByDescending { it.novel.favoriteAt }
        .flatMap { novel -> novel.categories.ifEmpty { listOf(Category.UNCATEGORIZED_ID) }.map { it to novel } }
        .groupBy({ it.first }, { it.second })

    return categories.sortedBy { it.order }
        .filterNot { it.isSystemCategory && byCategory[it.id].isNullOrEmpty() }
        .map { category ->
            val novels = byCategory[category.id].orEmpty()

            OwnShelf(category.id, category.name.takeUnless { category.isSystemCategory }, novels.size,
                novels.take(MOSAIC_COVERS).map { item ->
                    OwnShelfCover(item.id, item.novel.asNovelCover().fetchable())
                })
        }
}
