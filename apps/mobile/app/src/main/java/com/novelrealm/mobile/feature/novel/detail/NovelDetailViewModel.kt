package com.novelrealm.mobile.feature.novel.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The page of a novel gathers several sources. Only the novel itself is required: when another source fails, its
 * part of the page stays empty. A change of the reading progress or of a bookmark shows at once and the server
 * follows; when the server refuses it, the page reloads what the server holds.
 */
class NovelDetailViewModel(
    private val novelId: Long,
    private val novelRepository: NovelRepository,
    private val chapterRepository: ChapterRepository,
    private val progressRepository: ProgressRepository,
    private val favoriteRepository: FavoriteRepository,
    private val commentRepository: CommentRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(NovelDetailUiState(novelId = novelId))
    val uiState: StateFlow<NovelDetailUiState> = mutableUiState.asStateFlow()

    init {
        load()
    }

    fun onAction(action: NovelDetailAction) {
        val current = mutableUiState.value

        when (action) {
            NovelDetailAction.Retry -> load()
            NovelDetailAction.RefreshProgress -> refreshOnReturn()
            NovelDetailAction.ToggleSortOrder -> mutableUiState.update { it.copy(ascending = !it.ascending) }
            is NovelDetailAction.ChangeSelection -> mutableUiState.update { it.afterSelection(action.change) }
            is NovelDetailAction.MarkChapterRead -> markChapterRead(action.chapterId, action.read)
            is NovelDetailAction.MarkAllRead -> markChapters(current.chapters.map { it.id }, action.read)
            is NovelDetailAction.MarkSelectedRead -> markChapters(current.selection.selectedIds.toList(), action.read)
            is NovelDetailAction.MarkReadUpTo -> markChapters(current.chapterIdsUpTo(action.chapterId), read = true)
            NovelDetailAction.MarkReadUpToSelection -> markChapters(current.chapterIdsUpToSelection(), read = true)
            is NovelDetailAction.ToggleBookmark -> toggleBookmark(action.chapterId)
            is NovelDetailAction.BookmarkSelected -> bookmarkSelected(action.bookmarked)
            // The screen handles the rest: navigation, and the library through its own ViewModel.
            is NovelDetailAction.OpenChapter, NovelDetailAction.OpenReviews, NovelDetailAction.Back,
            is NovelDetailAction.Library,
            -> Unit
        }
    }

    private fun load() {
        mutableUiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val chapters = async { fetchChapters() }
            val progress = launch { refreshProgress() }

            when (val detail = novelRepository.getNovelDetail(novelId)) {
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoading = false, error = detail.userMessage()) }
                is ApiResult.Success -> {
                    val sortedChapters = chapters.await()
                    progress.join()
                    mutableUiState.update { it.copy(isLoading = false, novel = detail.data, chapters = sortedChapters) }
                }
            }
        }
    }

    /** The first showing of the page comes while it loads, which fetches the progress already. */
    private fun refreshOnReturn() {
        if (!mutableUiState.value.isLoading) viewModelScope.launch { refreshProgress() }
    }

    private suspend fun refreshProgress() = coroutineScope {
        val progress = async { progressRepository.getNovelProgress(novelId) }
        val favorites = async { favoriteRepository.getForNovel(novelId) }
        val commentCounts = async { commentRepository.getCountsByNovel(novelId) }

        progress.await().dataOrNull()?.let { entries ->
            mutableUiState.update { it.copy(progress = entries.associateBy { entry -> entry.chapterId }) }
        }

        favorites.await().dataOrNull()?.let { entries ->
            val chapterIds = entries.map { favorite -> favorite.chapterId }.toSet()
            mutableUiState.update { it.copy(favoriteChapterIds = chapterIds) }
        }

        commentCounts.await().dataOrNull()?.let { counts ->
            mutableUiState.update { it.copy(commentCounts = counts) }
        }
    }

    private suspend fun fetchChapters(): List<ChapterResponse> =
        chapterRepository.getChapters(novelId).dataOrNull().orEmpty().sortedBy { it.chapterNumber }

    private fun markChapterRead(chapterId: Long, read: Boolean) {
        mutableUiState.update { it.withReadState(listOf(chapterId), read) }
        viewModelScope.launch {
            if (progressRepository.markRead(chapterId, read) is ApiResult.Error) refreshProgress()
        }
    }

    private fun markChapters(chapterIds: List<Long>, read: Boolean) {
        if (chapterIds.isEmpty()) return

        mutableUiState.update { it.withReadState(chapterIds, read) }
        viewModelScope.launch {
            if (progressRepository.markBatch(chapterIds, read) is ApiResult.Error) refreshProgress()
        }
    }

    private fun toggleBookmark(chapterId: Long) {
        val wasBookmarked = chapterId in mutableUiState.value.favoriteChapterIds

        mutableUiState.update { it.withBookmarks(listOf(chapterId), bookmarked = !wasBookmarked) }
        viewModelScope.launch {
            val result = if (wasBookmarked) {
                favoriteRepository.remove(chapterId)
            } else {
                favoriteRepository.add(chapterId)
            }

            if (result is ApiResult.Error) refreshProgress()
        }
    }

    /** The server bookmarks one chapter per call, so the calls of a selection run in parallel. */
    private fun bookmarkSelected(bookmarked: Boolean) {
        val chapterIds = mutableUiState.value.selection.selectedIds.toList()

        if (chapterIds.isEmpty()) return

        mutableUiState.update { it.withBookmarks(chapterIds, bookmarked) }
        viewModelScope.launch {
            chapterIds.map { id ->
                async { if (bookmarked) favoriteRepository.add(id) else favoriteRepository.remove(id) }
            }.awaitAll()

            refreshProgress()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                NovelDetailViewModel(
                    novelId = createSavedStateHandle().toRoute<NovelDetailRoute>().novelId,
                    novelRepository = container.novelRepository,
                    chapterRepository = container.chapterRepository,
                    progressRepository = container.progressRepository,
                    favoriteRepository = container.favoriteRepository,
                    commentRepository = container.commentRepository,
                )
            }
        }
    }
}
