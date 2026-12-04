package com.novelrealm.mobile.ui.detail.novel

import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.repository.discussion.CommentRepository
import com.novelrealm.mobile.data.repository.library.FavoriteRepository
import com.novelrealm.mobile.data.repository.library.ProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReadingRepositories(
    val progress: ProgressRepository,
    val favorite: FavoriteRepository,
    val comment: CommentRepository,
)

/**
 * Marks the chapters of the novel read or unread and bookmarks them. A change shows at once and the server follows;
 * when the server refuses it, the page reloads what the server holds.
 */
class ReadingProgressActions(
    private val novelId: Long,
    private val repositories: ReadingRepositories,
    private val state: MutableStateFlow<NovelDetailUiState>,
    private val scope: CoroutineScope,
) {

    suspend fun refresh() = coroutineScope {
        val progress = async { repositories.progress.getNovelProgress(novelId) }
        val favorites = async { repositories.favorite.getForNovel(novelId) }
        val commentCounts = async { repositories.comment.getCountsByNovel(novelId) }

        progress.await().dataOrNull()?.let { entries ->
            state.update { it.copy(progress = entries.associateBy { entry -> entry.chapterId }) }
        }
        favorites.await().dataOrNull()?.let { entries ->
            state.update { it.copy(favoriteChapterIds = entries.map { favorite -> favorite.chapterId }.toSet()) }
        }
        commentCounts.await().dataOrNull()?.let { counts ->
            state.update { it.copy(commentCounts = counts) }
        }
    }

    fun markChapterRead(chapterId: Long, read: Boolean) {
        state.update { it.withReadState(listOf(chapterId), read) }
        scope.launch {
            if (repositories.progress.markRead(chapterId, read) is ApiResult.Error) refresh()
        }
    }

    fun markAllChapters(read: Boolean) {
        markChapters(state.value.chapters.map { it.id }, read)
    }

    fun markSelected(read: Boolean) {
        markChapters(state.value.selection.selectedIds.toList(), read)
    }

    fun markUpToRead(chapterId: Long) {
        val chapters = state.value.chapters
        val target = chapters.firstOrNull { it.id == chapterId } ?: return

        markChapters(chapters.filter { it.chapterNumber <= target.chapterNumber }.map { it.id }, read = true)
    }

    /** Takes the chapter number, not the place in the list, so that the result does not depend on the sort order. */
    fun markUpToSelection() {
        val current = state.value
        val furthest = current.selection.furthestIn(current.chapters) ?: return

        markUpToRead(furthest.id)
    }

    fun toggleChapterFavorite(chapterId: Long) {
        val wasFavorite = chapterId in state.value.favoriteChapterIds

        state.update {
            val ids = it.favoriteChapterIds
            it.copy(favoriteChapterIds = if (wasFavorite) ids - chapterId else ids + chapterId)
        }
        scope.launch {
            val result = if (wasFavorite) {
                repositories.favorite.remove(chapterId)
            } else {
                repositories.favorite.add(chapterId)
            }
            if (result is ApiResult.Error) refresh()
        }
    }

    /** The server bookmarks one chapter per call, so the calls of a selection run in parallel. */
    fun setSelectedFavorite(favorite: Boolean) {
        val chapterIds = state.value.selection.selectedIds.toList()
        if (chapterIds.isEmpty()) return

        state.update {
            val ids = it.favoriteChapterIds
            it.copy(favoriteChapterIds = if (favorite) ids + chapterIds else ids - chapterIds.toSet())
        }
        scope.launch {
            chapterIds.map { id ->
                async { if (favorite) repositories.favorite.add(id) else repositories.favorite.remove(id) }
            }.awaitAll()
            refresh()
        }
    }

    private fun markChapters(chapterIds: List<Long>, read: Boolean) {
        if (chapterIds.isEmpty()) return

        state.update { it.withReadState(chapterIds, read) }
        scope.launch {
            if (repositories.progress.markBatch(chapterIds, read) is ApiResult.Error) refresh()
        }
    }
}

private fun NovelDetailUiState.withReadState(chapterIds: List<Long>, read: Boolean): NovelDetailUiState {
    val changed = chapterIds.associateWith { id ->
        (progress[id] ?: ChapterProgressDto(chapterId = id)).copy(read = read)
    }

    return copy(progress = progress + changed)
}
